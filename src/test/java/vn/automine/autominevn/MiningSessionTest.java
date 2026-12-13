package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MiningSessionTest {
    @Test
    void advancesOnlyAfterConfirmedBlockAndCompletesAtEnd() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(0, 2, 0));
        area.setSecond(new BlockPos(1, 2, 0));
        MiningSession session = new MiningSession();

        session.start(area);
        assertEquals(MiningSession.State.RUNNING, session.state());
        assertNull(session.currentTarget());
        assertEquals(0, session.completed());

        session.setCurrentTarget(new BlockPos(0, 2, 0));
        session.markCurrentMined();
        assertEquals(1, session.completed());
        assertNull(session.currentTarget());

        session.setCurrentTarget(new BlockPos(1, 2, 0));
        session.markCurrentMined();
        assertEquals(MiningSession.State.COMPLETED, session.state());
        assertEquals(100, session.progressPercent());
        assertNull(session.currentTarget());
    }

    @Test
    void invalidRestartClearsOldProgressAndTarget() {
        AreaSelection valid = new AreaSelection();
        valid.setFirst(new BlockPos(0, 2, 0));
        valid.setSecond(new BlockPos(1, 2, 0));
        MiningSession session = new MiningSession();
        session.start(valid);
        session.markCurrentMined();
        assertEquals(50, session.progressPercent());

        session.start(new AreaSelection());

        assertEquals(MiningSession.State.ERROR, session.state());
        assertEquals(0, session.total());
        assertEquals(0, session.completed());
        assertEquals(0, session.progressPercent());
        assertNull(session.currentTarget());
    }


    @Test
    void rejectsOversizedAreaWithoutStartingMining() {
        AreaSelection huge = new AreaSelection();
        huge.setFirst(new BlockPos(Integer.MIN_VALUE, 0, Integer.MIN_VALUE));
        huge.setSecond(new BlockPos(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        MiningSession session = new MiningSession();

        session.start(huge);

        assertEquals(MiningSession.State.ERROR, session.state());
        assertEquals(0, session.total());
        assertEquals(0, session.progressPercent());
        assertNull(session.currentTarget());
        assertTrue(session.statusMessage().contains("quá lớn"));
    }

    @Test
    void activePlanUsesSnapshotOfSelectedCorners() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(0, 2, 0));
        area.setSecond(new BlockPos(1, 2, 0));
        MiningSession session = new MiningSession();
        session.start(area);
        session.setCurrentTarget(new BlockPos(0, 2, 0));

        area.setFirst(new BlockPos(20, 2, 20));
        area.setSecond(new BlockPos(30, 2, 30));

        assertEquals(2, session.total());
        assertEquals(new BlockPos(0, 2, 0), session.currentTarget());
    }

    @Test
    void transientFailuresNeverAutoPauseOrAdvanceProgress() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(0, 0, 0));
        area.setSecond(new BlockPos(0, 0, 0));
        MiningSession session = new MiningSession();
        session.start(area);
        session.setCurrentTarget(new BlockPos(0, 0, 0));

        for (int attempt = 1; attempt <= 20; attempt++) {
            assertTrue(session.markCurrentFailed("temporary " + attempt));
            assertEquals(MiningSession.State.RUNNING, session.state());
            assertEquals(0, session.completed());
            assertEquals(new BlockPos(0, 0, 0), session.currentTarget());
        }
    }

    @Test
    void pauseAndResumePreserveCurrentTarget() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(3, 5, 7));
        area.setSecond(new BlockPos(3, 5, 7));
        MiningSession session = new MiningSession();
        session.start(area);
        session.setCurrentTarget(new BlockPos(3, 5, 7));
        session.togglePause();

        assertEquals(MiningSession.State.PAUSED, session.state());
        assertNull(session.currentTarget());

        session.togglePause();
        assertEquals(new BlockPos(3, 5, 7), session.currentTarget());
    }

    @Test
    void confirmedMiningResetsRetryCounterForNextBlock() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(0, 0, 0));
        area.setSecond(new BlockPos(1, 0, 0));
        MiningSession session = new MiningSession();
        session.start(area);
        session.setCurrentTarget(new BlockPos(0, 0, 0));

        assertTrue(session.markCurrentFailed("temporary"));
        assertEquals(1, session.retriesForCurrent());
        session.markCurrentMined();
        session.setCurrentTarget(new BlockPos(1, 0, 0));

        assertEquals(1, session.completed());
        assertEquals(0, session.retriesForCurrent());
        assertEquals(new BlockPos(1, 0, 0), session.currentTarget());
    }

    @Test
    void newlyAppearedBlockCanReopenPreviouslyCountedEmptyCell() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(0, 0, 0));
        area.setSecond(new BlockPos(2, 0, 0));
        MiningSession session = new MiningSession();
        session.start(area);

        session.markCurrentMined();
        session.markCurrentMined();
        assertEquals(2, session.completed());
        assertEquals(MiningSession.State.RUNNING, session.state());

        session.reopenOneCompletedCell();

        assertEquals(1, session.completed());
        assertEquals(MiningSession.State.RUNNING, session.state());
    }

    @Test
    void failureNeverAdvancesTheCurrentTarget() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(4, 2, 7));
        area.setSecond(new BlockPos(4, 2, 7));
        MiningSession session = new MiningSession();
        session.start(area);
        BlockPos expected = new BlockPos(4, 2, 7);
        session.setCurrentTarget(expected);

        assertTrue(session.markCurrentFailed("not confirmed"));
        assertEquals(expected, session.currentTarget());
        assertEquals(0, session.completed());
    }

}

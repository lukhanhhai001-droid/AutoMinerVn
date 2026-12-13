package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;

/**
 * Small, deterministic state machine for one selected mining plan.
 *
 * It deliberately does not perform game actions. The client controller must
 * call markCurrentMined only after the client/server world state confirms the
 * target is no longer the original block, and must pause on unresolved errors.
 */
public final class MiningSession {
    public enum State {
        IDLE, RUNNING, PAUSED, STOPPED, COMPLETED, ERROR
    }

    private State state = State.IDLE;
    private AreaSelection area;
    private long total;
    private long completed;
    private int retriesForCurrent;
    private String statusMessage = "Chưa bắt đầu";

    public void start(AreaSelection selection) {
        // Clear previous session data first so an invalid restart cannot expose
        // stale progress or targets from an older mining plan.
        area = null;
        total = 0;
        completed = 0;
        retriesForCurrent = 0;

        if (selection == null || !selection.isComplete() || selection.blockCount() <= 0
                || !selection.isWithinBlockLimit()) {
            state = State.ERROR;
            statusMessage = selection != null && selection.isComplete()
                && selection.blockCount() > AreaSelection.MAX_BLOCKS
                ? "Khu vực quá lớn (tối đa 1.000.000 block)" : "Khu vực chưa hợp lệ";
            return;
        }
        // Snapshot both corners so later selection edits cannot mutate an active plan.
        AreaSelection snapshot = new AreaSelection();
        snapshot.setFirst(selection.first());
        snapshot.setSecond(selection.second());
        area = snapshot;
        total = SerpentinePlanner.size(snapshot);
        completed = 0;
        retriesForCurrent = 0;
        state = State.RUNNING;
        statusMessage = "Đang chạy";
    }

    public void togglePause() {
        if (state == State.RUNNING) {
            state = State.PAUSED;
            statusMessage = "Đã tạm dừng";
        } else if (state == State.PAUSED) {
            state = State.RUNNING;
            statusMessage = "Đang chạy";
        }
    }

    public void stop() {
        if (state != State.IDLE) {
            state = State.STOPPED;
            statusMessage = "Đã dừng";
        }
    }

    public BlockPos currentTarget() {
        if (state != State.RUNNING || area == null || completed >= total) return null;
        return SerpentinePlanner.positionAt(area, completed);
    }

    /** Call only after the target block change is confirmed by the world. */
    public void markCurrentMined() {
        if (state != State.RUNNING || completed >= total) return;
        completed++;
        retriesForCurrent = 0;
        if (completed >= total) {
            state = State.COMPLETED;
            statusMessage = "Hoàn thành khu vực";
        }
    }

    /** Advances past a block currently occupied by the player without trying to break it. */
    public void skipCurrent(String reason) {
        if (state != State.RUNNING || completed >= total) return;
        completed++;
        retriesForCurrent = 0;
        statusMessage = reason == null ? "Bỏ qua block đang bị chiếm chỗ" : reason;
        if (completed >= total) {
            state = State.COMPLETED;
            statusMessage = "Hoàn thành khu vực";
        }
    }

    /**
     * Records a transient failure without pausing the session. The client
     * controller applies a cooldown before retrying, so temporary server lag,
     * missed raycasts, or delayed block updates do not stop unattended mining.
     * Safety-critical conditions are handled separately and may still pause.
     */
    public boolean markCurrentFailed(String reason) {
        if (state != State.RUNNING) return false;
        retriesForCurrent++;
        statusMessage = "Đang thử lại (" + retriesForCurrent + "): "
            + (reason == null ? "Chưa đào được block" : reason);
        return true;
    }

    public State state() { return state; }
    public long total() { return total; }
    public long completed() { return completed; }
    public int retriesForCurrent() { return retriesForCurrent; }
    public String statusMessage() { return statusMessage; }

    public int progressPercent() {
        if (total <= 0) return 0;
        return (int) Math.min(100L, completed * 100L / total);
    }

    public int currentLayer() {
        BlockPos target = currentTarget();
        return target == null ? 0 : target.getY();
    }
}

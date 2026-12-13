package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;

/** Session state for random, layer-by-layer mining inside a selected cuboid. */
public final class MiningSession {
    public enum State { IDLE, RUNNING, PAUSED, STOPPED, COMPLETED, ERROR }

    private State state = State.IDLE;
    private AreaSelection area;
    private long total;
    private long completed;
    private int retriesForCurrent;
    private String statusMessage = "Chưa bắt đầu";
    private BlockPos currentTarget;

    public void start(AreaSelection selection) {
        area = null;
        total = 0;
        completed = 0;
        retriesForCurrent = 0;
        currentTarget = null;

        if (selection == null || !selection.isComplete() || selection.blockCount() <= 0
                || !selection.isWithinBlockLimit()) {
            state = State.ERROR;
            statusMessage = selection != null && selection.isComplete()
                && selection.blockCount() > AreaSelection.MAX_BLOCKS
                ? "Khu vực quá lớn (tối đa 1.000.000 block)" : "Khu vực chưa hợp lệ";
            return;
        }

        AreaSelection snapshot = new AreaSelection();
        snapshot.setFirst(selection.first());
        snapshot.setSecond(selection.second());
        area = snapshot;
        total = snapshot.blockCount();
        state = State.RUNNING;
        statusMessage = "Đang đào ngẫu nhiên theo từng lớp";
    }

    public void togglePause() {
        if (state == State.RUNNING) {
            state = State.PAUSED;
            statusMessage = "Đã tạm dừng";
        } else if (state == State.PAUSED) {
            state = State.RUNNING;
            statusMessage = "Đang đào ngẫu nhiên theo từng lớp";
        }
    }

    public void stop() {
        if (state != State.IDLE) {
            state = State.STOPPED;
            currentTarget = null;
            statusMessage = "Đã dừng";
        }
    }

    public BlockPos currentTarget() {
        return state == State.RUNNING ? currentTarget : null;
    }

    public void setCurrentTarget(BlockPos target) {
        if (state != State.RUNNING) return;
        currentTarget = target == null ? null : target.toImmutable();
    }

    /** Call only after the target cell is confirmed empty. */
    public void markCurrentMined() {
        if (state != State.RUNNING) return;
        currentTarget = null;
        retriesForCurrent = 0;
        if (completed < total) completed++;
        finishIfComplete();
    }

    public void finishIfComplete() {
        if (state == State.RUNNING && total > 0 && completed >= total) {
            completed = total;
            currentTarget = null;
            state = State.COMPLETED;
            statusMessage = "Hoàn thành khu vực";
        }
    }

    /** Reopen a cell previously counted as empty when a new block appears there. */
    public void reopenOneCompletedCell() {
        if (state != State.RUNNING) return;
        if (completed > 0) completed--;
        statusMessage = "Có block mới trong vùng; ưu tiên quét lại từ lớp cao";
    }

    public void skipCurrent(String reason) {
        if (state != State.RUNNING) return;
        currentTarget = null;
        retriesForCurrent = 0;
        if (completed < total) completed++;
        statusMessage = reason == null ? "Đã bỏ qua block" : reason;
        finishIfComplete();
    }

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
        return (int)Math.min(100L, completed * 100L / total);
    }

    public int currentLayer() {
        BlockPos target = currentTarget();
        return target == null ? 0 : target.getY();
    }
}

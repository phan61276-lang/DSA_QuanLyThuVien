package library.model;

public record WaitRequest(String memberId, int priorityLevel, long requestSeq)
        implements Comparable<WaitRequest> {
    @Override
    public int compareTo(WaitRequest o) {
        int cmp = Integer.compare(this.priorityLevel, o.priorityLevel);
        if (cmp != 0) return cmp;
        return Long.compare(this.requestSeq, o.requestSeq);
    }
}
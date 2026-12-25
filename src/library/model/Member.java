package library.model;

import java.util.Locale;
import java.util.Objects;

public class Member {
    private final String memberId;
    private String fullName;
    private int priorityLevel; // 1: Giang vien, 2: SV nam cuoi, 3: Thuong
    private int activeLoans;

    public Member(String memberId, String fullName, int priorityLevel) {
        if (memberId == null || memberId.isBlank()) throw new IllegalArgumentException("MSSV khong duoc de trong");
        if (fullName == null || fullName.isBlank()) throw new IllegalArgumentException("Ho ten khong duoc de trong");
        if (priorityLevel < 1 || priorityLevel > 3) throw new IllegalArgumentException("Muc uu tien tu 1 den 3");
        this.memberId = memberId.trim().toUpperCase(Locale.ROOT);
        this.fullName = fullName.trim();
        this.priorityLevel = priorityLevel;
        this.activeLoans = 0;
    }

    public String getMemberId() { return memberId; }
    public String getFullName() { return fullName; }
    public int getPriorityLevel() { return priorityLevel; }
    public int getActiveLoans() { return activeLoans; }

    public boolean canBorrow(int maxLimit) { return activeLoans < maxLimit; }
    public void incLoans() { activeLoans++; }
    public void decLoans() { if (activeLoans > 0) activeLoans--; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Member m)) return false;
        return memberId.equals(m.memberId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(memberId);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s | Dang muon: %d", memberId, fullName, activeLoans);
    }
}

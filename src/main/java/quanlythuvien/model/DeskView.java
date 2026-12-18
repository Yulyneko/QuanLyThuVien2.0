package quanlythuvien.model;

import java.util.List;

/**
 * Reader account as seen by the librarian after entering the reader's code at
 * the service desk: profile, quota, pending reservations and active loans.
 *
 * @param profile        reader profile
 * @param currentLoans   loans still out
 * @param remainingQuota books the reader may still borrow
 * @param reservations   pending reservations, oldest first
 * @param activeLoans    loans out or waiting for inspection
 * @param blockReason    why the card cannot borrow, {@code null} when allowed
 */
public record DeskView(
        ReaderProfile profile,
        int currentLoans,
        int remainingQuota,
        List<DeskReservation> reservations,
        List<LoanSummary> activeLoans,
        String blockReason) {

    /** Copies the lists so callers cannot mutate the view. */
    public DeskView {
        reservations = List.copyOf(reservations);
        activeLoans = List.copyOf(activeLoans);
    }

    /** @return reader profile */
    public ReaderProfile getProfile() {
        return profile;
    }

    /** @return loans still out */
    public int getCurrentLoans() {
        return currentLoans;
    }

    /** @return books the reader may still borrow */
    public int getRemainingQuota() {
        return remainingQuota;
    }

    /** @return pending reservations, oldest first */
    public List<DeskReservation> getReservations() {
        return reservations;
    }

    /** @return loans out or waiting for inspection */
    public List<LoanSummary> getActiveLoans() {
        return activeLoans;
    }

    /** @return why the card cannot borrow, {@code null} when allowed */
    public String getBlockReason() {
        return blockReason;
    }

    /** @return true when a card or quota reason blocks new checkouts */
    public boolean isBlocked() {
        return blockReason != null && !blockReason.isBlank();
    }

    /** @return true when at least one reservation can be handed over now */
    public boolean isHasReadyReservation() {
        return reservations.stream().anyMatch(DeskReservation::ready);
    }
}

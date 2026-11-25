package com.saigonbite.ofdh.dataaccess;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only report queries (UC4). The SQL is coded in the implementation JdbcReportQueryDao; every method takes the hubs
 * and an inclusive period [from, to] and returns one row per hub (or per hub and hour). Author: 523H0009.
 */
public interface ReportQueryDao {
    record HubMoney(long hubId, String hubName, long onlineReceived, long cashReceived) {}
    record HubAmount(long hubId, String hubName, long amount) {}
    record HourCount(long hubId, String hubName, int hour, long accepted) {}
    record ActiveInterval(long hubId, String hubName, int capacity, LocalDateTime acceptedAt, LocalDateTime readyAt) {}
    record DeliveryDuration(long hubId, String hubName, String state, LocalDateTime pickedUpAt, LocalDateTime outcomeAt) {}

    List<HubMoney> sumReceivedPayments(List<Long> hubIds, LocalDate from, LocalDate to);
    List<HubAmount> sumCompletedRefunds(List<Long> hubIds, LocalDate from, LocalDate to);
    List<HubAmount> sumOutstandingCod(List<Long> hubIds, LocalDate from, LocalDate to);
    List<HourCount> countAcceptedByHourAndHub(List<Long> hubIds, LocalDate from, LocalDate to);
    List<ActiveInterval> activeIntervals(List<Long> hubIds, LocalDate from, LocalDate to);
    List<DeliveryDuration> deliveryDurations(List<Long> hubIds, LocalDate from, LocalDate to);
}

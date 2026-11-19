package com.saigonbite.ofdh.domain;

/** Reason for a failed delivery (UC2 exception 4). Author: 523H0009. */
public enum FailureReason {
    CustomerUnreachable, AddressNotFound, CustomerRefused, Other
}

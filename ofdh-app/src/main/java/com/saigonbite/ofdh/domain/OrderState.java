package com.saigonbite.ofdh.domain;

/** States of the Order state machine (2.2.1). Author: 523H0009. */
public enum OrderState {
    PendingKitchen, Accepted, Rejected, Cancelled, Preparing, Ready, PickedUp, Delivered, Failed
}

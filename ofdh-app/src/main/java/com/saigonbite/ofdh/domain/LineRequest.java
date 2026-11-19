package com.saigonbite.ofdh.domain;

/** One cart line: a menu item and a quantity. Author: 523H0009. */
public record LineRequest(Long itemId, int quantity) {
}

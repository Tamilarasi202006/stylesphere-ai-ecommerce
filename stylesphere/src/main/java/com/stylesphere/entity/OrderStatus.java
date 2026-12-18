package com.stylesphere.entity;

/** Lifecycle statuses for customer orders, stored as strings in the database. */
public enum OrderStatus {
    PLACED,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED
}

package com.example.ceffeshop_mobileappdev.security;

/**
 * Constants for Spring Security authorities.
 */
public final class AuthoritiesConstants {

    public static final String ADMIN = "ROLE_ADMIN";

    public static final String USER = "ROLE_USER";

    public static final String ANONYMOUS = "ROLE_ANONYMOUS";

    public static final String MANAGER = "ROLE_MANAGER";
    public static final String SELLER = "ROLE_SELLER";
    public static final String BUYER = "ROLE_BUYER";

    public static final String CASHIER = "ROLE_CASHIER";
    public static final String BARISTA = "ROLE_BARISTA";
    public static final String WAITER = "ROLE_WAITER";
    public static final String CUSTOMER = "ROLE_CUSTOMER";

    private AuthoritiesConstants() {}
}

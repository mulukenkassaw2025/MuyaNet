package com.muyanet.app.data.model

enum class AccountStatus {
    /** Setup or required approval has not been completed. */
    PENDING,

    /** The account is available for normal use. */
    ACTIVE,

    /** Access has been restricted by an administrative action. */
    SUSPENDED,

    /** The account has been intentionally disabled. */
    DEACTIVATED
}
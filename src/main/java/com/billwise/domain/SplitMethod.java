package com.billwise.domain;

/** How an expense amount is divided between its participants. */

public enum SplitMethod {
    /** Everyone pays the same amount. */
    EQUAL,
    /** Each participant pays a percentage; percentages total 100. */
    PERCENTAGE,
    /** Each participant pays an exact amount; amounts total the expense. */
    CUSTOM
}

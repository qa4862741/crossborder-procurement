package com.crossborder.procurement.domain.enums;

/**
 * Group-buy scope: DOMESTIC means a group buy inside China (destination fixed to CN
 * and shipping is always free); OVERSEAS keeps the original cross-border terms.
 */
public enum GroupScope {
    DOMESTIC,
    OVERSEAS
}

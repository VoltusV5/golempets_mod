package ru.voltusv.golempets.golem.core.domain;

public record NotificationKey(
    ProblemCode code,
    String detailId
) {
}

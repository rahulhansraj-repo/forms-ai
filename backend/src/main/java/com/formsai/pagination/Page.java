package com.formsai.pagination;

import java.util.List;
import java.util.function.Function;

public record Page<T>(List<T> items, String nextCursor) {

    public static <T> Page<T> fromOverfetch(List<T> rows, int limit, Function<T, String> cursorOf) {
        List<T> items = rows.subList(0, Math.min(limit, rows.size()));
        boolean hasMore = rows.size() > limit;
        return new Page<>(items, hasMore ? cursorOf.apply(items.get(items.size() - 1)) : null);
    }

    public <R> Page<R> map(Function<T, R> mapper) {
        return new Page<>(items.stream().map(mapper).toList(), nextCursor);
    }
}

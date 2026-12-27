package com.formsai.pagination;

import com.formsai.exception.ValidationException;
import java.util.List;
import java.util.Map;

public final class PageLimit {

    private static final int MAX = 100;

    private PageLimit() {
    }

    public static int require(int limit) {
        if (limit < 1 || limit > MAX) {
            throw new ValidationException("The request parameters are not valid.", Map.of("issues",
                    List.of(Map.of("path", "limit", "message", "The limit must be between 1 and " + MAX + "."))));
        }
        return limit;
    }
}

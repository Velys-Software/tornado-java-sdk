package io.tornadoapi.sdk.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Defensive copies for lists read from JSON (tolerates {@code null} lists and elements). */
final class ModelLists {
    private ModelLists() {
    }

    static <T> List<T> copy(List<T> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return Collections.unmodifiableList(new ArrayList<>(list));
    }
}

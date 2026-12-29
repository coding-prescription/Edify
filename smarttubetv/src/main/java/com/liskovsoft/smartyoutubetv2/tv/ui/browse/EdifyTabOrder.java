package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import java.util.ArrayList;
import java.util.List;

final class EdifyTabOrder {
    private final List<Integer> ids = new ArrayList<>();

    EdifyTabOrder(String savedOrder, int[] defaults) {
        List<Integer> available = new ArrayList<>();
        for (int id : defaults) available.add(id);
        if (savedOrder != null) {
            for (String token : savedOrder.split(",")) {
                try {
                    int id = Integer.parseInt(token);
                    if (available.contains(id) && !ids.contains(id)) ids.add(id);
                } catch (NumberFormatException ignored) {
                    // Invalid saved IDs leave the default destination available.
                }
            }
        }
        for (int id : defaults) if (!ids.contains(id)) ids.add(id);
    }

    int at(int index) {
        return ids.get(index);
    }

    boolean canMove(int id, int direction, Integer hiddenId) {
        return neighbor(ids.indexOf(id), direction, hiddenId) >= 0;
    }

    boolean move(int id, int direction, Integer hiddenId) {
        int index = ids.indexOf(id);
        int target = neighbor(index, direction, hiddenId);
        if (target < 0) return false;
        ids.set(index, ids.get(target));
        ids.set(target, id);
        return true;
    }

    private int neighbor(int index, int direction, Integer hiddenId) {
        if (index < 0 || Math.abs(direction) != 1) return -1;
        int target = index + direction;
        if (target >= 0 && target < ids.size() && ids.get(target).equals(hiddenId)) target += direction;
        return target >= 0 && target < ids.size() ? target : -1;
    }

    String serialize() {
        StringBuilder result = new StringBuilder();
        for (int id : ids) {
            if (result.length() != 0) result.append(',');
            result.append(id);
        }
        return result.toString();
    }
}

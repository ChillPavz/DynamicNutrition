package com.chillpavz.dynamicnutrition.client;

import java.util.HashMap;
import java.util.Map;

import com.chillpavz.dynamicnutrition.Constants;
import com.chillpavz.dynamicnutrition.platform.Services;

/**
 * The name a player reads for an item namespace, from the loader's mod list. A namespace no mod owns
 * (a datapack's, or one a mod registers under another id) shows as itself, and a loader that fails
 * to answer is logged once and treated the same way: the browser must open whatever the mod list holds.
 */
final class ModNames {

    private static final Map<String, String> CACHE = new HashMap<>();
    private static boolean failureLogged;

    private ModNames() {
    }

    static String of(String namespace) {
        return CACHE.computeIfAbsent(namespace, ModNames::lookUp);
    }

    private static String lookUp(String namespace) {
        try {
            String name = Services.PLATFORM.modDisplayName(namespace);
            return name == null || name.isBlank() ? namespace : name;
        } catch (RuntimeException | LinkageError e) {
            if (!failureLogged) {
                failureLogged = true;
                Constants.LOG.warn("Could not read mod names for the food browser, showing mod ids: {}", e.toString());
            }
            return namespace;
        }
    }
}

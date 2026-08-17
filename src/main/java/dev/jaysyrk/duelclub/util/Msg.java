package dev.jaysyrk.duelclub.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

public final class Msg {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static Component prefix = Component.empty();

    private Msg() {
    }

    public static void setPrefix(String raw) {
        prefix = MM.deserialize(raw == null ? "" : raw);
    }

    public static Component raw(String text, Object... placeholders) {
        return MM.deserialize(text, resolvers(placeholders));
    }

    public static Component of(String text, Object... placeholders) {
        return prefix.append(raw(text, placeholders));
    }

    private static TagResolver resolvers(Object... placeholders) {
        if (placeholders.length == 0) {
            return TagResolver.empty();
        }
        if (placeholders.length % 2 != 0) {
            throw new IllegalArgumentException("placeholders must be key/value pairs");
        }
        TagResolver.Builder builder = TagResolver.builder();
        for (int i = 0; i < placeholders.length; i += 2) {
            String key = String.valueOf(placeholders[i]);
            Object value = placeholders[i + 1];
            if (value instanceof Component component) {
                builder.resolver(Placeholder.component(key, component));
            } else {
                builder.resolver(Placeholder.unparsed(key, String.valueOf(value)));
            }
        }
        return builder.build();
    }
}

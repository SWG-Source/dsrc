package script.library;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Single-writer records. A gallery observer may read only the signed settings on its own combat event. */
abstract class outpost_social extends outpost_systems
{
    static void check(boolean ok, String why)
    {
        if (!ok)
            throw new IllegalArgumentException(why);
    }

    static String hash(String text)
    {
        try
        {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte octet : bytes)
                result.append(Integer.toHexString(0x100 | (octet & 255)).substring(1));
            return result.toString();
        }
        catch (NoSuchAlgorithmException ex)
        {
            throw new IllegalStateException(ex);
        }
    }

    static long natural(String value)
    {
        check(value != null && value.matches("0|[1-9][0-9]*"), "Expected an unsigned decimal");
        return Long.parseLong(value);
    }

    static int positive(String value)
    {
        long number = natural(value);
        check(number > 0 && number <= Integer.MAX_VALUE, "Expected a positive server integer");
        return (int)number;
    }

    static obj_id object(String value)
    {
        obj_id result = obj_id.getObjId(natural(value));
        check(isIdValid(result) && result.getValue() > 0, "Invalid object identity");
        return result;
    }

    static String plain(String raw)
    {
        check(raw != null && !raw.trim().isEmpty() && raw.equals(raw.trim()) && raw.length() <= 1024,
            "A nonempty single line is required");
        for (int i = 0; i < raw.length(); ++i)
        {
            char ch = raw.charAt(i);
            check(!Character.isISOControl(ch) && Character.getType(ch) != Character.FORMAT
                && !Character.isSurrogate(ch) && ch != '\\' && ch != '<' && ch != '>',
                "Unsupported formatting in plain text");
        }
        check(raw.equals(filterText(raw)), "Text did not pass the galaxy filter");
        return raw;
    }

    static boolean member(int guild, obj_id actor)
    {
        return guild > 0 && playerHere(actor) && getGuildId(actor) == guild && enrolled(guild, actor);
    }

    static boolean enrolled(int guild, obj_id actor)
    {
        obj_id[] members = guild > 0 ? guildGetMemberIds(guild) : null;
        return isIdValid(actor) && members != null && Arrays.asList(members).contains(actor);
    }

    static boolean grouped(obj_id group, obj_id actor)
    {
        if (!isIdValid(group) || !playerHere(actor) || !group.equals(getGroupObject(actor)))
            return false;
        obj_id[] members = getGroupMemberIds(group);
        return members != null && Arrays.asList(members).contains(actor);
    }

    static final class Book
    {
        final obj_id host;
        final Entry rule;
        final String key;
        final int now;
        private final Map<String, String> policy = new HashMap<>();
        final TreeMap<String, String> rows = new TreeMap<>();
        final long version;

        Book(Entry rule, obj_id host, String... fields) throws InterruptedException
        {
            this(rule, host, null, fields);
        }

        static Book duelListener(Entry rule, obj_id host, obj_id defender) throws InterruptedException
        {
            check(isIdValid(defender), "Missing combat event owner");
            return new Book(rule, host, defender, "volume", "pit", "left", "right", "starts", "ends");
        }

        private Book(Entry rule, obj_id host, obj_id defender, String... fields) throws InterruptedException
        {
            if (defender == null) outpost_extension.authorize(rule, host);
            else outpost_extension.galleryReceiver(rule, defender, host);
            this.rule = rule;
            this.host = host;
            this.now = getCalendarTime();
            check(now > 0, "The galaxy clock is unavailable");
            String config = outpost_extension.configurationText(rule);
            Set<String> names = new HashSet<>(Arrays.asList(fields));
            names.add("host");
            check(config.endsWith("\n") && config.indexOf('\r') < 0, "Use LF-terminated social settings");
            for (String line : config.substring(0, config.length() - 1).split("\n", -1))
            {
                int equals = line.indexOf('=');
                check(equals > 0 && equals < line.length() - 1, "Incomplete social setting");
                String name = line.substring(0, equals);
                String value = line.substring(equals + 1);
                check(names.remove(name) && value.equals(value.trim()), "Unexpected social setting");
                policy.put(name, value);
            }
            check(names.isEmpty() && identity(host).equals(setting("host")), "Wrong host or missing settings");
            if ("M231".equals(rule.value("feature")))
                check(outpost_extension.binding(rule).integer("organization") == amount("guild"), "Wrong guild registrar");
            key = "outpost.social." + rule.value("scope") + ".state";
            if (defender != null)
            {
                check(defender.equals(subject("left")) || defender.equals(subject("right")), "Unregistered fighter");
                version = 0;
                return;
            }
            String[] stored = read(host, key, rule);
            if (stored.length == 0)
                version = 0;
            else
            {
                check((stored.length & 1) == 1, "Damaged Outpost ledger");
                version = natural(stored[0]);
                check(version > 0, "Damaged Outpost sequence");
                for (int i = 1; i < stored.length; i += 2)
                    check(rows.put(stored[i], stored[i + 1]) == null, "Duplicate Outpost record");
            }
        }

        String setting(String field)
        {
            String value = policy.get(field);
            check(value != null, "Missing signed setting");
            return value;
        }

        int amount(String field) { return positive(setting(field)); }
        obj_id subject(String field) { return object(setting(field)); }
        long until(String duration)
        {
            long end = (long)now + amount(duration);
            check(end <= Integer.MAX_VALUE, "The deadline exceeds the supported galaxy calendar");
            return end;
        }
        boolean alive(String field) { return has(field) && now < num(field); }

        void calendar()
        {
            check(amount("starts") < amount("ends") && now >= amount("starts") && now < amount("ends"),
                "Outside the approved window");
        }

        boolean inVolume(obj_id actor)
        {
            String volume = setting("volume");
            return playerHere(actor) && isInWorld(host) && hasTriggerVolume(host, volume)
                && sameFrame(getLocation(actor), getLocation(host)) && isInTriggerVolume(host, volume, actor);
        }

        boolean here(obj_id actor) { return nearby(actor, host, INTERACTION); }
        boolean has(String field) { return rows.containsKey(field); }
        boolean matches(String field, String value) { return value != null && value.equals(rows.get(field)); }
        boolean is(String field, obj_id who) { return isIdValid(who) && matches(field, identity(who)); }
        String get(String field)
        {
            String result = rows.get(field);
            check(result != null, "No active record");
            return result;
        }
        long num(String field) { return natural(get(field)); }
        long numOr(String field, long alternate) { return has(field) ? num(field) : alternate; }
        obj_id who(String field) { return object(get(field)); }
        void put(String field, String value)
        {
            check(value != null && !value.isEmpty() && value.length() <= 4096, "Invalid ledger value");
            rows.put(field, value);
        }
        void put(String field, long number) { put(field, Long.toString(number)); }
        void put(String field, obj_id actor) { put(field, identity(actor)); }
        void omit(String prefix) { rows.keySet().removeIf(key -> key.startsWith(prefix)); }
        void expect(long revision)
        {
            check(version == revision, "The record changed. Refresh and confirm the current revision.");
        }
        long next() { return Math.addExact(version, 1); }

        // A complete record and its monotonic version replace the same ObjVar.
        // A retirement writes the version even when there is no remaining payload.
        long commit()
        {
            String[] current = read(host, key, rule);
            check((current.length == 0 ? 0 : natural(current[0])) == version, "Concurrent record change");
            String[] data = new String[1 + 2 * rows.size()];
            data[0] = Long.toString(next());
            int i = 1;
            for (Map.Entry<String, String> item : rows.entrySet())
            {
                data[i++] = item.getKey();
                data[i++] = item.getValue();
            }
            save(host, key, rule, data);
            return next();
        }

        // A live grant also needs a witness on this object. Reload cannot revive it.
        void witness(String ticket) throws InterruptedException
        {
            check(utils.setScriptVar(host, key + ".active", get(ticket)), "Cannot open a live grant");
        }
        boolean witnessed(String ticket) throws InterruptedException
        {
            return has(ticket) && utils.hasScriptVar(host, key + ".active")
                && matches(ticket, utils.getStringScriptVar(host, key + ".active"));
        }
    }
}

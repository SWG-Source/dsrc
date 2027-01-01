package script.library;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Rules and owner-local storage shared by the personal feature readers.
 *  Keep a whole transition in one persistent string array, inside the authority
 *  callback. No route accepts raw object-variable names or revision overrides. */
abstract class outpost_personal extends script.base_script
{
    static void ensure(boolean ok, String message)
    {
        if (!ok) throw new IllegalArgumentException(message);
    }

    static boolean liveObject(obj_id o)
    {
        return isIdValid(o) && o.isAuthoritative() && !o.isBeingDestroyed() && exists(o);
    }

    static void playerHere(obj_id who)
    {
        ensure(liveObject(who) && isPlayer(who) && isPlayerConnected(who) && isInWorld(who) &&
            !isDead(who) && !isIncapacitated(who), "An active character is required");
    }

    static boolean sameId(obj_id a, obj_id b)
    {
        return isIdValid(a) && a.equals(b);
    }

    static boolean validPoint(location p)
    {
        return p != null && p.area != null && !p.area.isEmpty() && Float.isFinite(p.x) &&
            Float.isFinite(p.y) && Float.isFinite(p.z);
    }

    static boolean sameCell(location a, location b)
    {
        return validPoint(a) && validPoint(b) && a.area.equals(b.area) &&
            ((!isIdValid(a.cell) && !isIdValid(b.cell)) || sameId(a.cell, b.cell));
    }

    static double separation(location a, location b)
    {
        if (!sameCell(a, b)) return Double.POSITIVE_INFINITY;
        double x = (double)a.x - b.x, y = (double)a.y - b.y, z = (double)a.z - b.z;
        return Math.sqrt(x * x + y * y + z * z);
    }

    static String oid(obj_id o)
    {
        ensure(isIdValid(o), "Missing game object");
        return Long.toString(o.getValue());
    }

    static String key(Entry rule, String leaf)
    {
        return "outpost.personal." + rule.value("scope") + "." + leaf;
    }

    static String[] raw(obj_id host, String key)
    {
        if (!hasObjVar(host, key)) return null;
        String[] values = getStringArrayObjVar(host, key);
        ensure(values != null && values.length >= 3, "Incomplete personal history");
        for (String s : values) ensure(s != null, "Incomplete personal data");
        return values;
    }

    static String[] previous(Entry rule, obj_id host, String leaf)
    {
        String[] prior = raw(host, key(rule, leaf));
        if (prior == null) return new String[0];
        ensure(prior[0].equals(rule.id) && prior[1].equals(rule.fingerprint),
            "Migrate or restore the earlier personal record before changing it");
        return Arrays.copyOfRange(prior, 2, prior.length);
    }

    static void write(Entry rule, obj_id host, String leaf, String... data) throws InterruptedException
    {
        outpost_extension.authorize(rule, host);
        ensure(data.length > 0 && data.length <= 512, "Personal record limit");
        String[] saved = new String[data.length + 2];
        saved[0] = rule.id;
        saved[1] = rule.fingerprint;
        for (int i = 0; i < data.length; ++i)
        {
            ensure(data[i] != null && data[i].length() <= 768, "Oversize personal record");
            saved[i+2] = data[i];
        }
        String field = key(rule, leaf);
        ensure(setObjVar(host, field, saved) && Arrays.equals(saved, getStringArrayObjVar(host, field)),
            "Personal state write is uncertain. Re-read the original object");
    }

    static long exactLong(String value)
    {
        long parsed = Long.parseLong(value);
        ensure(Long.toString(parsed).equals(value), "Use a canonical whole number");
        return parsed;
    }

    static String tag(String value)
    {
        ensure(value != null && value.matches("[a-z][a-z0-9_]{0,63}"), "Unknown field name");
        return value;
    }

    static final class Terms
    {
        final Entry rule;
        final String[] lines;
        final Map<String,String> terms = new HashMap<>();
        int index = 1;

        Terms(Entry rule)
        {
            this.rule = rule;
            String feature = rule.value("feature");
            lines = outpost_extension.configurationText(rule).split("\n", -1);
            ensure(lines[0].equals("outpost-personal/1 " + feature + " " + rule.value("binding")),
                "Personal policy is bound to a different project");
            switch (feature)
            {
            case "M095":
                value("stat", "token");
                number("cap", 1, 100000000);
                value("slots", "slots");
                number("windowSec", 1, 300);
                break;
            case "M108":
                number("windowSec", 1, 60);
                break;
            case "M109":
                number("rangeCm", 1, 25600);
                number("radiusCm", 1, 2000);
                number("riseCm", 0, 5000);
                break;
            case "M114":
                number("presets", 1, 16);
                number("counselorRangeCm", 1, 1600);
                break;
            case "M133":
                value("station", "object");
                break;
            case "M148":
                number("maxAgeSec", 1, 1800);
                break;
            case "M155":
                number("entries", 1, 128);
                break;
            case "M186":
                number("pageSize", 1, 100);
                value("properties", "tokens");
                break;
            case "M210":
                number("history", 1, 32);
                number("radiusCm", 1, 3200);
                break;
            case "M248":
                number("gatherCm", 1, 1600);
                number("maxGuests", 1, 32);
                value("building", "object");
                value("rooms", "tokens");
                value("waypoints", "points");
                number("legTimeoutSec", 1, 300);
                break;
            case "M434":
                number("offerSec", 1, 60);
                number("rangeMeters", 1, 100000);
                break;
            case "M453":
                value("station", "object");
                number("useRangeCm", 1, 1600);
                number("cameraRadiusCm", 1, 6400);
                number("yawLimitDeg", 1, 180);
                number("pitchLimitDeg", 1, 89);
                number("fieldOfViewDeg", 10, 100);
                number("durationSec", 1, 300);
                break;
            case "M490":
                value("scene", "token");
                number("originXCm", -100000000, 100000000);
                number("originZCm", -100000000, 100000000);
                number("cellCm", 1, 10000000);
                number("columns", 1, 256);
                number("rows", 1, 256);
                value("migrateFrom", "migration");
                break;
            default: throw new IllegalArgumentException("Unknown personal operation");
            }
            if ("M490".equals(feature))
                ensure(terms.get("scene").equals(outpost_extension.binding(rule).value("world")),
                    "Keep the survey chart on its approved world");
            ensure(index == lines.length - 1 && lines[index].isEmpty(), "Personal policy line count");
        }

        private String read(String name)
        {
            ensure(index < lines.length && lines[index].startsWith(name + "="), "Expected " + name);
            String input = lines[index++].substring(name.length() + 1);
            terms.put(name, input);
            return input;
        }

        private void number(String name, int low, int high)
        {
            long v = exactLong(read(name));
            ensure(v >= low && v <= high, "Out of range " + name);
        }

        private void value(String name, String kind)
        {
            String input = read(name);
            if ("object".equals(kind)) ensure(exactLong(input) > 0, "Station identity");
            else if ("migration".equals(kind))
                ensure(input.equals("none") || input.matches("[a-f0-9]{64}"), "Earlier chart revision");
            else if ("token".equals(kind)) tag(input);
            else if ("points".equals(kind))
            {
                String[] rooms = string("rooms").split(",");
                String[] anchors = input.split(",", -1);
                ensure(rooms.length >= 2 && anchors.length == rooms.length, "One anchor per room");
                for (String p : anchors)
                {
                    String[] xyz = p.split(":", -1);
                    ensure(xyz.length == 3, "Expected x:y:z in centimetres");
                    for (String n : xyz)
                    {
                        long v = exactLong(n);
                        ensure(v >= -100000 && v <= 100000, "Outside interior bounds");
                    }
                }
            }
            else
            {
                String[] parts = input.split(",", -1);
                ensure(parts.length <= 32, "Too many fields");
                Set<String> unique = new HashSet<>();
                for (String part : parts) ensure(unique.add(tag(part)), "Duplicate field");
            }
        }

        int number(String name) { return Integer.parseInt(terms.get(name)); }
        String string(String name) { return terms.get(name); }
    }

    static Terms hosted(Entry rule, obj_id host) throws InterruptedException
    {
        outpost_extension.authorize(rule, host);
        return new Terms(rule);
    }

    static Terms personal(Entry rule, obj_id actor) throws InterruptedException
    {
        playerHere(actor);
        return hosted(rule, actor);
    }
}

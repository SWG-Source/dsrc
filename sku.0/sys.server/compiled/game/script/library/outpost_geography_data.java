package script.library;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Data shared by the geography hooks. No policy can name a script or supply an actor. */
abstract class outpost_geography_data extends script.base_script
{
    static final int LIMIT = 100000000; // signed centimetres
    static final int SCALE = 10000;     // basis points
    static final int FILE_LIMIT = 96 * 1024;

    static void checkGeo(boolean ok, String message)
    {
        if (!ok)
            throw new IllegalArgumentException(message);
    }

    static String sha(byte[] bytes)
    {
        try
        {
            char[] hex = "0123456789abcdef".toCharArray();
            StringBuilder out = new StringBuilder(64);
            for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
                out.append(hex[(b & 255) >>> 4]).append(hex[b & 15]);
            return out.toString();
        }
        catch (NoSuchAlgorithmException unavailable)
        {
            throw new IllegalStateException(unavailable);
        }
    }

    static String hashText(String value)
    {
        return sha(value.getBytes(StandardCharsets.UTF_8));
    }

    static String label(String value)
    {
        checkGeo(value != null && value.matches("[a-z][a-z0-9_-]{0,63}"), "Expected a geography label");
        return value;
    }

    static String sceneName(String value)
    {
        checkGeo(value != null && value.matches("[a-z][a-z0-9_]{0,62}"), "Expected a game scene");
        return value;
    }

    static long whole(String value, long low, long high)
    {
        long n = Long.parseLong(value);
        checkGeo(n >= low && n <= high && Long.toString(n).equals(value), "Invalid geography integer");
        return n;
    }

    static int cm(String value)
    {
        return (int)whole(value, -LIMIT, LIMIT);
    }

    static int size(String value)
    {
        return (int)whole(value, 1, LIMIT);
    }

    static int units(String value)
    {
        return (int)whole(value, 0, SCALE);
    }

    static boolean geoHost(obj_id object)
    {
        return isIdValid(object) && object.isLoaded() && object.isAuthoritative()
            && !object.isBeingDestroyed() && exists(object);
    }

    static location actorHere(obj_id actor)
    {
        checkGeo(geoHost(actor) && isPlayer(actor) && isPlayerConnected(actor) && isPlayerActive(actor)
            && isInWorld(actor) && !isDead(actor) && !isIncapacitated(actor), "A live authoritative player is required");
        location at = getLocation(actor);
        checkGeo(at != null && getCurrentSceneName().equals(at.area) &&
            Float.isFinite(at.x) && Float.isFinite(at.y) && Float.isFinite(at.z), "Unknown player position");
        return at;
    }

    static outpost_clearance.Bed requireBed(location at)
    {
        outpost_clearance.Bed sample=outpost_clearance.bed(at,0f);
        checkGeo(sample!=null, "Require the active outdoor terrain reader and loaded tile");
        return sample;
    }

    static int centimetres(float metres)
    {
        checkGeo(Float.isFinite(metres) && Math.abs(metres) <= LIMIT / 100, "Position outside the supported scene");
        return (int)Math.round(metres * 100.0);
    }

    static location marker(Entry rule, obj_id station, obj_id player) throws InterruptedException
    {
        outpost_extension.authorize(rule,station);
        actorHere(player);
        checkGeo(geoHost(station) && isObjectPersisted(station) && !isMob(station) && !isSpaceScene()
            && isInWorldCell(station) && isInWorldCell(player)
            && hasScript(station,"outpost.world.geography_station")
            && rule.id.equals(getStringObjVar(station,"outpost.geography.station"))
            && outpost_systems.nearby(player,station,outpost_systems.INTERACTION),
            "Use this enrolled station in person");
        location at=getLocation(station);
        checkGeo(at!=null && getCurrentSceneName().equals(at.area),"Station outside the current scene");
        return at;
    }

    static long galaxyMillis()
    {
        int now = getCalendarTime();
        checkGeo(now > 0, "The galaxy clock is unavailable");
        return now * 1000L;
    }

    static boolean among(String[] names, String value)
    {
        return value != null && Arrays.asList(names).contains(value);
    }

    // Hash exactly the private policy bytes before parsing. The only optional
    // ordering is the order of declared paths, connections and lookup tables.
    static final class Policy
    {
        final Entry rule, base;
        final String scene, key, seal;
        final String[] rows;
        int at;

        Policy(Entry rule)
        {
            byte[] policy = outpost_extension.configurationBytes(rule);
            checkGeo(policy != null && policy.length > 0 && policy.length <= FILE_LIMIT, "Missing or oversized geography policy");
            byte[] data = policy.clone();
            outpost_extension.configuration(rule, sha(data));
            this.rule = rule;
            base = outpost_extension.binding(rule);
            int count = 0, width = 0;
            for (byte c : data)
            {
                if (c == 10)
                {
                    checkGeo(width > 0 && ++count <= 4096, "Invalid geography row count");
                    width = 0;
                }
                else
                    checkGeo(c >= 32 && c <= 126 && ++width <= 2048, "Use printable ASCII rows up to 2048 bytes");
            }
            checkGeo(width == 0, "A policy must end with LF");
            rows = new String(data, 0, data.length - 1, StandardCharsets.US_ASCII).split("\n", -1);
            String[] header = read("outpost-geography/1", 3);
            checkGeo(header[0].equals(rule.value("feature")) && header[1].equals(base.id)
                && base.capability.equals(rule.value("owner")), "Policy belongs to a different signed entry");
            scene = sceneName(header[2]);
            // A data declaration retains its actual owner above. Its validated
            // family determines which geographic fields the policy must bind.
            String family=outpost_extension.family(rule);
            if (among(new String[]{"galaxy.terrain/1","galaxy.atmosphere/1","galaxy.world/1"}, family))
                checkGeo(scene.equals(base.value("world")), "Wrong approved scene");
            String identity = rule.id + "/" + rule.value("scope");
            key = "outpost.geo." + rule.value("feature") + ".k" + hashText(identity).substring(0, 24);
            seal = hashText(identity + "/" + rule.fingerprint + "/" + base.fingerprint + "/" + rule.value("revision"));
        }

        String[] read(String tag, int fields)
        {
            checkGeo(at < rows.length && fields >= 0 && fields <= 256, "Missing geography row " + tag);
            String[] data = rows[at++].split(" ", -1);
            checkGeo(data.length == fields + 1 && tag.equals(data[0]), "Wrong geography row " + at + " for " + tag);
            for (String word : data)
                checkGeo(!word.isEmpty(), "Use a single space between fields");
            return Arrays.copyOfRange(data, 1, data.length);
        }

        int count(String tag, int minimum, int maximum)
        {
            return (int)whole(read(tag, 1)[0], minimum, maximum);
        }

        void end()
        {
            checkGeo(at == rows.length, "Unexpected trailing geography records");
        }

        void local()
        {
            checkGeo(scene.equals(getCurrentSceneName()), "Operation belongs to a different scene");
        }

        // An authoritative host serializes writes to one record. A revision
        // mismatch holds the old data for migration instead of resetting it.
        String[] state(obj_id host) throws InterruptedException
        {
            outpost_extension.authorize(rule,host);
            checkGeo(geoHost(host) && isObjectPersisted(host), "A persistent authoritative host is required");
            if (!hasObjVar(host, key))
                return null;
            String[] stored = getStringArrayObjVar(host, key);
            checkGeo(stored != null && stored.length >= 2 && seal.equals(stored[0]), "Reconcile the prior geography record");
            for (String field : stored)
                checkGeo(field != null && !field.isEmpty(), "Damaged geography record");
            return Arrays.copyOfRange(stored, 1, stored.length);
        }

        void save(obj_id host, String[] expected, String... fields) throws InterruptedException
        {
            checkGeo(Arrays.equals(state(host), expected), "Geography record changed");
            String[] next = new String[fields.length + 1];
            next[0] = seal;
            for (int i = 0; i < fields.length; ++i)
            {
                checkGeo(fields[i] != null && !fields[i].isEmpty() && fields[i].length() <= 8192, "Invalid geography field");
                next[i + 1] = fields[i];
            }
            checkGeo(setObjVar(host, key, next) && Arrays.equals(state(host), fields), "Geography write requires reconciliation");
        }
    }
}

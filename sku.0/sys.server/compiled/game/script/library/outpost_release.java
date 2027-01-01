package script.library;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Read-only entry points into an operator-built Outpost release.
 * No player message, file path, script name or object variable is a source
 * of release data. The empty catalogue shipped here opts every hook out.
 */
public final class outpost_release
{
    private outpost_release() {}

    private static final Map<String, Entry> ENTRIES = load();

    private static Map<String, Entry> load()
    {
        Map<String, Entry> result = new HashMap<>();
        for (Entry entry : outpost_catalogue.entries())
        {
            if (entry == null || !entry.id.startsWith(entry.project + ".") ||
                result.put(entry.id, entry) != null)
                throw new IllegalStateException("Outpost entry identity conflict");
        }
        return Collections.unmodifiableMap(result);
    }

    /** Use this only with a constant capability and a server-selected name. */
    public static Entry require(String id, String capability)
    {
        Entry entry = ENTRIES.get(id);
        if (entry == null || !entry.capability.equals(capability))
            throw new IllegalArgumentException("Outpost entry missing or has a different capability");
        return entry;
    }

    public static boolean has(String id, String capability)
    {
        Entry entry = ENTRIES.get(id);
        return entry != null && entry.capability.equals(capability);
    }

    public static String galaxy() { return outpost_catalogue.galaxy(); }
    public static long sequence() { return outpost_catalogue.sequence(); }
    public static String release() { return outpost_catalogue.release(); }

    public static final class Entry
    {
        public final String id;
        public final String capability;
        public final String project;
        public final String version;
        public final String fingerprint;
        private final Map<String, String[]> fields;

        Entry(String id, String capability, String project, String version, String fingerprint, String[][] input)
        {
            if (input == null || input.length > 32 || !fingerprint.matches("[0-9a-f]{64}"))
                throw new IllegalArgumentException("Invalid Outpost entry");
            this.id = id;
            this.capability = capability;
            this.project = project;
            this.version = version;
            this.fingerprint = fingerprint;
            Map<String, String[]> result = new HashMap<>();
            for (String[] row : input)
            {
                if (row == null || row.length < 1 || row.length > 4097 || row[0] == null)
                    throw new IllegalArgumentException("Invalid Outpost field");
                String[] values = new String[row.length - 1];
                for (int i = 0; i < values.length; ++i)
                {
                    if (row[i + 1] == null)
                        throw new IllegalArgumentException("Missing Outpost value");
                    values[i] = row[i + 1];
                }
                if (result.put(row[0], values) != null)
                    throw new IllegalArgumentException("Duplicate Outpost field");
            }
            fields = Collections.unmodifiableMap(result);
        }

        private String[] field(String name)
        {
            String[] values = fields.get(name);
            if (values == null)
                throw new IllegalArgumentException("Unknown Outpost field");
            return values;
        }

        public String[] list(String name) { return field(name).clone(); }

        public String value(String name)
        {
            String[] values = field(name);
            if (values.length != 1)
                throw new IllegalArgumentException("Outpost field must have exactly one value");
            return values[0];
        }

        public int integer(String name) { return Integer.parseInt(value(name)); }
        public long number(String name) { return Long.parseLong(value(name)); }

        public boolean flag(String name)
        {
            String value = value(name);
            if ("true".equals(value))
                return true;
            if ("false".equals(value))
                return false;
            throw new IllegalArgumentException("Outpost field must be a boolean");
        }
    }

    // Keep untrusted values out of Java lexical processing, including escape sequences.
    static String text(String hex)
    {
        if ((hex.length() & 1) != 0 || hex.length() > 8192)
            throw new IllegalArgumentException("Invalid Outpost text size");
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; ++i)
        {
            int hi = Character.digit(hex.charAt(i * 2), 16);
            int lo = Character.digit(hex.charAt(i * 2 + 1), 16);
            if (hi < 0 || lo < 0)
                throw new IllegalArgumentException("Invalid Outpost text");
            bytes[i] = (byte) ((hi << 4) | lo);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }
}

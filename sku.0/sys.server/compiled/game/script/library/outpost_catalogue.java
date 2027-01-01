package script.library;

/**
 * No release installed. Replace this file only with a reviewed catalogue in
 * a separate source checkout, and compile it with the corresponding scripts.
 */
final class outpost_catalogue
{
    // Access through methods. An incremental build must never bake the
    // empty catalogue's identity into the separately compiled reader.
    static String galaxy() { return ""; }
    static long sequence() { return 0L; }
    static String release() { return ""; }
    private outpost_catalogue() {}

    static outpost_release.Entry[] entries()
    {
        return new outpost_release.Entry[0];
    }
}

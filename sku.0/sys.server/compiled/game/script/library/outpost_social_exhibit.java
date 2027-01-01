package script.library;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import script.custom_var;
import script.location;
import script.obj_id;
import script.palcolor_custom_var;
import script.ranged_int_custom_var;
import script.library.outpost_release.Entry;
import script.library.outpost_social_consent.Bronze;

/** A single transient gallery figure. Its source is the approved snapshot, never a copied player. */
public abstract class outpost_social_exhibit extends outpost_social
{
    private static final String SELECTOR = "outpost.social.exhibit.entry";
    private static final String BOARD = "outpost.systems.social_board";
    private static final String DISPLAY = "outpost.systems.exhibit_projection";
    private static final String ACTIVE = "outpost.social.exhibit.live";
    private static final String ARMED = "outpost.social.exhibit.armed";

    static boolean enabled(Book b)
    {
        return hasScript(b.host, BOARD) && b.rule.id.equals(getStringObjVar(b.host, SELECTOR))
            && b.rule.id.equals(getStringObjVar(b.host, "outpost.social.board.entry"));
    }

    /** These are the native display bodies used by performance.createHolographicBackup. */
    private static String body(int species, int gender)
    {
        String name;
        switch (species)
        {
            case SPECIES_HUMAN: name = "human"; break;
            case SPECIES_RODIAN: name = "rodian"; break;
            case SPECIES_TRANDOSHAN: name = "trandoshan"; break;
            case SPECIES_MON_CALAMARI: name = "moncal"; break;
            case SPECIES_WOOKIEE: name = "wookiee"; break;
            case SPECIES_BOTHAN: name = "bothan"; break;
            case SPECIES_TWILEK: name = "twilek"; break;
            case SPECIES_ZABRAK: name = "zabrak"; break;
            case SPECIES_ITHORIAN: name = "ithorian"; break;
            case SPECIES_SULLUSTAN: name = "sullustan"; break;
            default: throw new IllegalArgumentException("No native body for this species");
        }
        check(gender == GENDER_MALE || gender == GENDER_FEMALE, "No native display body for this character");
        return "object/mobile/hologram/" + name + (gender == GENDER_FEMALE ? "_female.iff" : "_male.iff");
    }

    static boolean pose(int posture)
    {
        return posture == POSTURE_UPRIGHT || posture == POSTURE_CROUCHED || posture == POSTURE_SITTING;
    }

    private static void model(obj_id figure, Bronze bronze) throws InterruptedException
    {
        check(!isObjectPersisted(figure) && isMob(figure) && !isPlayer(figure)
            && getSpecies(figure) == bronze.species && getGender(figure) == bronze.gender,
            "The installed display body differs from the founder");
        setCreatureStatic(figure, true);
        setWantSawAttackTriggers(figure, false);
        setInvulnerable(figure, true);
        setVisibleOnMapAndRadar(figure, false);
        setName(figure, "Guild casting");
        String combat = "systems.combat.credit_for_kills";
        if (hasScript(figure, combat)) detachScript(figure, combat);
        check(isCreatureStatic(figure) && isInvulnerable(figure) && !hasScript(figure, combat)
            && !getVisibleOnMapAndRadar(figure), "The body could not be isolated from normal play");
        custom_var[] controls = getAllCustomVars(figure);
        check(controls != null, "Missing display controls");
        Set<String> remaining = new HashSet<>(bronze.features.keySet());
        boolean tinted = false;
        for (custom_var control : controls)
        {
            String key = control.getVarName();
            if (control instanceof palcolor_custom_var)
            {
                // Use the native palette's nearest bronze tone. No material or texture is distributed.
                ((palcolor_custom_var)control).setToClosestColor(colors.PERU);
                remaining.remove(key);
                tinted = true;
            }
            else if (remaining.remove(key))
            {
                check(control instanceof ranged_int_custom_var, "Unexpected model control");
                ranged_int_custom_var scalar = (ranged_int_custom_var)control;
                int value = bronze.features.get(key);
                check(value >= scalar.getMinRangeInclusive() && value <= scalar.getMaxRangeInclusive(),
                    "A face control is outside the installed model's supported range");
                scalar.setValue(value);
                check(scalar.getValue() == value, "The display body rejected a control");
            }
        }
        check(tinted && remaining.isEmpty(), "This body cannot represent the whole casting");
        setScale(figure, bronze.scale);
        setYaw(figure, bronze.yaw);
        setPostureClientImmediate(figure, bronze.posture);
        check(getPosture(figure) == bronze.posture && getScale(figure) == bronze.scale,
            "The display body rejected the captured posture or scale");
    }

    // Both ends hold this transient record. No caller can nominate an object for deletion.
    private static String[] ticket(obj_id object) throws InterruptedException
    {
        if (!live(object) || !utils.hasScriptVar(object, ACTIVE)) return null;
        String[] value = utils.getStringArrayScriptVar(object, ACTIVE);
        return value != null && value.length == 10 ? value : null;
    }

    private static boolean owned(obj_id figure, String[] t) throws InterruptedException
    {
        return t != null && live(figure) && figure.isAuthoritative() && !figure.isBeingDestroyed()
            && identity(figure).equals(t[3]) && !isPlayer(figure) && !isObjectPersisted(figure)
            && t[6].startsWith("object/mobile/hologram/") && t[6].equals(getTemplateName(figure))
            && Arrays.equals(t, ticket(figure));
    }

    private static void erase(obj_id figure)
    {
        hideFromClient(figure, true);
        setCreatureCoverVisibility(figure, false);
        destroyObject(figure);
    }

    static void removeDisplay(obj_id exhibit) throws InterruptedException
    {
        if (!runsOn(exhibit)) return;
        String[] t = ticket(exhibit);
        if (t == null || !identity(exhibit).equals(t[2])) return;
        // Drop the host witness before calling any native action that might trigger a callback.
        utils.removeScriptVar(exhibit, ACTIVE);
        obj_id figure = object(t[3]);
        if (owned(figure, t)) erase(figure);
    }

    private static boolean confirmed(obj_id figure, String[] t) throws InterruptedException
    {
        if (!owned(figure, t) || !hasScript(figure, DISPLAY)) return false;
        Entry e = outpost_extension.require(t[0], "M008");
        obj_id host = object(t[2]), viewer = object(t[4]);
        if (!live(host) || !host.isAuthoritative() || host.isBeingDestroyed() || !hasScript(host, BOARD)
            || !Arrays.equals(t, ticket(host)) || !e.fingerprint.equals(t[1])
            || !e.id.equals(getStringObjVar(host, SELECTOR)) || !e.id.equals(getStringObjVar(host, "outpost.social.board.entry")))
            return false;
        String stamp = "outpost.extensions." + e.value("scope");
        if (!e.id.equals(getStringObjVar(host, stamp + ".entry"))
            || !e.fingerprint.equals(getStringObjVar(host, stamp + ".pin"))) return false;
        // Read the owner's current revision while running on the child. Only the board may write it.
        String[] rows = getStringArrayObjVar(host, "outpost.social." + e.value("scope") + ".state");
        if (rows == null || rows.length < 5 || !e.id.equals(rows[0]) || !e.fingerprint.equals(rows[1])
            || !t[5].equals(rows[2])) return false;
        boolean subject = false;
        for (int i = 3; i + 1 < rows.length; i += 2)
            if ("subject".equals(rows[i])) subject = t[7].equals(rows[i + 1]);
        int guild = positive(t[9]);
        location a = getLocation(host), b = getLocation(figure);
        return subject && enrolled(guild, object(t[7])) && outpost_social_consent.guildHall(host, object(t[8]), guild)
            && nearby(viewer, host, INTERACTION) && sameFrame(a, b) && a.x == b.x && a.z == b.z;
    }

    static boolean visible(Book b) throws InterruptedException
    {
        String[] t = ticket(b.host);
        if (t == null) return false;
        boolean keep = false;
        try
        {
            keep = enabled(b) && b.rule.id.equals(t[0]) && Long.toString(b.version).equals(t[5])
                && confirmed(object(t[3]), t);
            return keep;
        }
        finally
        {
            if (!keep) removeDisplay(b.host);
        }
    }

    static boolean requested(Book b, obj_id viewer) throws InterruptedException
    {
        String[] t = ticket(b.host);
        return t != null && identity(viewer).equals(t[4]);
    }

    public static boolean viewCasting(String id, obj_id exhibit, obj_id viewer, long approval)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M008");
        Book b = new Book(e, exhibit, "guild", "founder", "hall");
        b.expect(approval);
        Bronze snapshot = outpost_social_consent.exhibitView(id, exhibit, viewer);
        if (!enabled(b) || snapshot == null || snapshot.revision != approval || !pose(snapshot.posture)) return false;
        if (visible(b)) return requested(b, viewer);
        String template = body(snapshot.species, snapshot.gender);
        check(template.equals(getObjectTemplateName(getObjectTemplateCrc(template))), "Display template absent from this server");
        obj_id figure = createObject(template, getLocation(exhibit));
        if (!live(figure)) return false;
        boolean shown = false;
        try
        {
            hideFromClient(figure, true);
            model(figure, snapshot);
            String[] t = { id, e.fingerprint, identity(exhibit), identity(figure), identity(viewer),
                Long.toString(approval), template, b.setting("founder"), b.setting("hall"), b.setting("guild") };
            if (!utils.setScriptVar(figure, ACTIVE, t) || !utils.setScriptVar(exhibit, ACTIVE, t)
                || attachScript(figure, DISPLAY) != SCRIPT_CONTINUE || !utils.hasScriptVar(figure, ARMED)
                || !confirmed(figure, t)) return false;
            hideFromClient(figure, false);
            shown = true;
            return true;
        }
        finally
        {
            if (!shown)
            {
                String[] existing = ticket(exhibit);
                if (existing != null && identity(figure).equals(existing[3])) utils.removeScriptVar(exhibit, ACTIVE);
                // This object was created above and has never been handed to another owner.
                if (live(figure) && !figure.isBeingDestroyed()) erase(figure);
            }
        }
    }

    public static boolean endCasting(String id, obj_id exhibit, obj_id viewer, long approval)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M008");
        Book b = new Book(e, exhibit, "guild", "founder", "hall");
        b.expect(approval);
        if (!b.here(viewer) || (!requested(b, viewer) && !b.is("subject", viewer))) return false;
        removeDisplay(exhibit);
        return true;
    }

    /** The figure has its own cleanup callback even if the original host disappears. */
    protected static boolean supervise(obj_id figure) throws InterruptedException
    {
        if (!runsOn(figure)) return false;
        String[] t = ticket(figure);
        if (!owned(figure, t)) return false;
        boolean kept = false;
        try
        {
            kept = confirmed(figure, t) && utils.setScriptVar(figure, ARMED, t[5])
                && messageTo(figure, "outpostCastingCheck", null, performance.PERFORMANCE_HEARTBEAT_TIME, false);
            return kept;
        }
        catch (IllegalArgumentException | IllegalStateException disabled)
        {
            return false;
        }
        finally
        {
            if (!kept && !figure.isBeingDestroyed()) erase(figure);
        }
    }

    protected static void discard(obj_id figure) throws InterruptedException
    {
        if (runsOn(figure) && owned(figure, ticket(figure))) erase(figure);
    }
}

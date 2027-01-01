package script.library;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Closed server extension catalogue. Only trusted methods select a feature.
 *  An entry binds a specific revision of its base operation and approved data.
 *  The host script remains responsible for checking actors and event inputs. */
public final class outpost_extension extends script.base_script
{
    private outpost_extension() {}

    private static final String CAPABILITY = "galaxy.extension/1";
    private static final Map<Entry, String> text = Collections.synchronizedMap(new WeakHashMap<Entry, String>());

    private static void requireState(boolean ok)
    {
        if (!ok)
            throw new IllegalArgumentException("Unapproved Outpost feature, binding, configuration or host");
    }

    private static String owner(String feature)
    {
        switch (feature)
        {
            case "M108":
            case "M109":
            case "M124":
                return "galaxy.ability/1";
            case "M133":
                return "galaxy.activity/1";
            case "M164":
                return "galaxy.assembly/1";
            case "M482":
            case "M483":
            case "M484":
            case "M485":
                return "galaxy.atmosphere/1";
            case "M095":
                return "galaxy.benefit/1";
            case "M134":
                return "galaxy.companion/1";
            case "M008":
            case "M049":
            case "M059":
            case "M244":
            case "M275":
            case "M279":
            case "M359":
            case "M488":
                return "galaxy.consent/1";
            case "M408":
                return "galaxy.contest/1";
            case "M035":
            case "M036":
            case "M040":
            case "M064":
            case "M204":
            case "M272":
            case "M404":
                return "galaxy.custody/1";
            case "M490":
                return "galaxy.discovery/1";
            case "M186":
            case "M187":
            case "M188":
            case "M190":
            case "M198":
                return "galaxy.economy/1";
            case "M062":
            case "M072":
            case "M087":
                return "galaxy.equipment/1";
            case "M236":
            case "M494":
                return "galaxy.event/1";
            case "M366":
                return "galaxy.faction/1";
            case "M005":
            case "M033":
                return "galaxy.grant/1";
            case "M248":
                return "galaxy.hireling/1";
            case "M465":
                return "galaxy.instance/1";
            case "M017":
            case "M453":
                return "galaxy.interaction/1";
            case "M229":
            case "M231":
            case "M393":
                return "galaxy.organization/1";
            case "M210":
                return "galaxy.placement/1";
            case "M114":
                return "galaxy.progression/1";
            case "M148":
                return "galaxy.quest/1";
            case "M178":
            case "M214":
            case "M237":
            case "M397":
                return "galaxy.reservation/1";
            case "M155":
                return "galaxy.resource/1";
            case "M271":
                return "galaxy.rules/1";
            case "M098":
                return "galaxy.schematic/1";
            case "M420":
            case "M430":
            case "M433":
            case "M434":
                return "galaxy.ship/1";
            case "M126":
                return "galaxy.social/1";
            case "M082":
                return "galaxy.strings/1";
            case "M218":
            case "M463":
            case "M466":
            case "M476":
            case "M477":
            case "M478":
            case "M496":
                return "galaxy.terrain/1";
            case "M431":
            case "M432":
            case "M442":
            case "M491":
            case "M492":
                return "galaxy.trajectory/1";
            case "M424":
            case "M468":
            case "M495":
            case "M498":
                return "galaxy.transit/1";
            case "M377":
            case "M403":
            case "M405":
            case "M409":
                return "galaxy.vehicle/1";
            case "M480":
            case "M500":
                return "galaxy.world/1";
            default: throw new IllegalArgumentException("Unknown Outpost feature");
        }
    }

    /** Both entries must come from this catalogue. No fallback to an earlier policy. */
    private static String declaration(String feature)
    {
        switch (feature)
        {
            case "M005": return "galaxy.host-m005/1";
            case "M008": return "galaxy.host-m008/1";
            case "M033": return "galaxy.host-m033/1";
            case "M035": return "galaxy.host-m035/1";
            case "M036": return "galaxy.host-m036/1";
            case "M040": return "galaxy.host-m040/1";
            case "M049": return "galaxy.host-m049/1";
            case "M059": return "galaxy.host-m059/1";
            case "M062": return "galaxy.host-m062/1";
            case "M064": return "galaxy.host-m064/1";
            case "M072": return "galaxy.host-m072/1";
            case "M082": return "galaxy.host-m082/1";
            case "M087": return "galaxy.host-m087/1";
            case "M095": return "galaxy.host-m095/1";
            case "M098": return "galaxy.host-m098/1";
            case "M109": return "galaxy.host-m109/1";
            case "M114": return "galaxy.host-m114/1";
            case "M124": return "galaxy.host-m124/1";
            case "M133": return "galaxy.host-m133/1";
            case "M134": return "galaxy.host-m134/1";
            case "M148": return "galaxy.host-m148/1";
            case "M164": return "galaxy.host-m164/1";
            case "M186": return "galaxy.host-m186/1";
            case "M187": return "galaxy.host-m187/1";
            case "M188": return "galaxy.host-m188/1";
            case "M190": return "galaxy.host-m190/1";
            case "M198": return "galaxy.host-m198/1";
            case "M204": return "galaxy.host-m204/1";
            case "M229": return "galaxy.host-m229/1";
            case "M231": return "galaxy.host-m231/1";
            case "M244": return "galaxy.host-m244/1";
            case "M271": return "galaxy.host-m271/1";
            case "M272": return "galaxy.host-m272/1";
            case "M275": return "galaxy.host-m275/1";
            case "M279": return "galaxy.host-m279/1";
            case "M359": return "galaxy.host-m359/1";
            case "M393": return "galaxy.host-m393/1";
            case "M404": return "galaxy.host-m404/1";
            case "M408": return "galaxy.host-m408/1";
            case "M420": return "galaxy.host-m420/1";
            case "M430": return "galaxy.host-m430/1";
            case "M431": return "galaxy.host-m431/1";
            case "M432": return "galaxy.host-m432/1";
            case "M433": return "galaxy.host-m433/1";
            case "M434": return "galaxy.host-m434/1";
            case "M442": return "galaxy.host-m442/1";
            case "M463": return "galaxy.host-m463/1";
            case "M468": return "galaxy.host-m468/1";
            case "M477": return "galaxy.host-m477/1";
            case "M488": return "galaxy.host-m488/1";
            case "M490": return "galaxy.host-m490/1";
            case "M491": return "galaxy.host-m491/1";
            case "M492": return "galaxy.host-m492/1";
            case "M495": return "galaxy.host-m495/1";
            case "M498": return "galaxy.host-m498/1";
            default: return "";
        }
    }

    public static Entry require(String id, String feature)
    {
        Entry rule = outpost_release.require(id, CAPABILITY);
        String expected = owner(feature);
        String actual = rule.value("owner");
        // Ground targeting belongs to a location command. Its nominal ability
        // family targets actors and cannot be used as the reticle declaration.
        boolean ordinary = !"M109".equals(feature) && expected.equals(actual);
        requireState(feature.equals(rule.value("feature")) &&
            (ordinary || (!actual.isEmpty() && declaration(feature).equals(actual))));
        if (text.get(rule) == null)
        {
            String scope = rule.value("scope");
            requireState(scope.matches("[a-z][a-z0-9_]{0,30}") &&
                id.equals(rule.project + ".ext." + scope) && rule.integer("revision") > 0);
            Entry base = outpost_release.require(rule.value("binding"), actual);
            requireState(base.project.equals(rule.project) && base.fingerprint.equals(rule.value("bindingPin")));
            StringBuilder data = new StringBuilder();
            String[] chunks = rule.list("configuration");
            requireState(chunks.length > 0 && chunks.length <= 32);
            for (String chunk : chunks)
            {
                requireState(!chunk.isEmpty() && chunk.length() <= 4096);
                data.append(chunk);
            }
            String body = data.toString();
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            requireState(bytes.length <= 98304 && body.endsWith("\n") && body.indexOf('\r') < 0 &&
                body.indexOf('\uFEFF') < 0 && body.indexOf('\0') < 0);
            checkDigest(rule, sha256(bytes));
            text.put(rule, body);
        }
        return rule;
    }

    /** Only the immediately preceding fingerprint can migrate in place.
     * The operator approves a named migration and its independent recovery step. */
    public static String approvedMigration(Entry rule, String priorPin)
    {
        current(rule);
        requireState(rule.integer("revision") > 1 && priorPin != null &&
            priorPin.matches("[0-9a-f]{64}") && !rule.fingerprint.equals(priorPin) &&
            priorPin.equals(rule.value("previousPin")));
        String migration = rule.value("migration");
        requireState(migration.matches("[a-z][a-z0-9_.-]{0,95}") &&
            rule.value("rollback").matches("[a-z][a-z0-9_.-]{0,95}"));
        return migration;
    }

    private static void current(Entry rule)
    {
        requireState(rule != null && require(rule.id, rule.value("feature")) == rule);
    }

    /** The action family controls the field grammar. The exact binding still
     * controls the authority. A declaration never grants the family's action. */
    public static String family(Entry rule)
    {
        current(rule);
        return owner(rule.value("feature"));
    }

    public static Entry binding(Entry rule)
    {
        current(rule);
        return outpost_release.require(rule.value("binding"), rule.value("owner"));
    }

    /** This guard belongs to the object receiving the engine callback. */
    public static void authorize(Entry rule, obj_id host) throws InterruptedException
    {
        requireState(isIdValid(host) && host.equals(getSelf()));
        checkPin(rule, host);
    }

    // The native hit evaluator runs on the attacker, before the result is
    // collapsed into the ordinary block animation. No client message is used.
    static void parryReceiver(Entry rule, obj_id attacker, obj_id defender) throws InterruptedException
    {
        requireState("M108".equals(rule.value("feature")) && isIdValid(attacker) && attacker.equals(getSelf()) &&
            attacker.isAuthoritative() && !attacker.equals(defender) && isIdValid(defender) &&
            hasScript(defender, "outpost.personal.guard"));
        checkPin(rule, defender);
    }

    // Native bounty reports originate on the current mission object. The
    // holder's opt-in cannot be reused by another warrant or a generic message.
    static void warrantReceiver(Entry rule, obj_id mission, obj_id hunter) throws InterruptedException
    {
        requireState("M148".equals(rule.value("feature")) && isIdValid(mission) && mission.equals(getSelf()) &&
            mission.isAuthoritative() && hasScript(mission,"systems.missions.dynamic.mission_bounty") &&
            isIdValid(hunter) && hunter.equals(getMissionHolder(mission)) &&
            hasScript(hunter,"outpost.personal.pursuit") && hasObjVar(hunter,"outpost.personalProbe") &&
            rule.id.equals(getStringObjVar(hunter,"outpost.personalProbe")));
        checkPin(rule,hunter);
    }

    // A stock move command runs on the actor. The controller retains its
    // own authority for undo, clearance checks and interruption recovery.
    static void roomReceiver(Entry rule, obj_id actor, obj_id host) throws InterruptedException
    {
        requireState("M210".equals(rule.value("feature")) && isIdValid(actor) && actor.equals(getSelf()) &&
            actor.isAuthoritative() && isPlayer(actor) && hasScript(actor,"player.player_building") &&
            isIdValid(host) && hasScript(host,"outpost.personal.room") &&
            hasObjVar(host,"outpost.personal.M210") && rule.id.equals(getStringObjVar(host,"outpost.personal.M210")));
        checkPin(rule,host);
    }

    // Combat projection runs synchronously on a named defender, with both
    // the arena and its opted-in listener on this authoritative server.
    static void galleryReceiver(Entry rule, obj_id defender, obj_id host) throws InterruptedException
    {
        requireState("M359".equals(rule.value("feature")) && isIdValid(defender) && defender.equals(getSelf()) &&
            defender.isAuthoritative() && isPlayer(defender) && hasScript(defender,"outpost.systems.social_gallery") &&
            hasObjVar(defender,"outpost.social.gallery.entry") &&
            rule.id.equals(getStringObjVar(defender,"outpost.social.gallery.entry")) &&
            isIdValid(host) && hasObjVar(defender,"outpost.social.gallery.host") &&
            host.equals(getObjIdObjVar(defender,"outpost.social.gallery.host")) &&
            !isMob(host) && hasScript(host,"outpost.systems.social_board") &&
            hasObjVar(host,"outpost.social.board.entry") && rule.id.equals(getStringObjVar(host,"outpost.social.board.entry")));
        checkPin(rule,host);
    }

    private static void checkPin(Entry rule, obj_id host)
    {
        current(rule);
        requireState(isIdValid(host) && host.isAuthoritative() && exists(host) && !host.isBeingDestroyed());
        String key = "outpost.extensions." + rule.value("scope");
        requireState(hasObjVar(host, key + ".entry") && hasObjVar(host, key + ".pin") &&
            rule.id.equals(getStringObjVar(host, key + ".entry")) &&
            rule.fingerprint.equals(getStringObjVar(host, key + ".pin")));
    }

    public static String configurationText(Entry rule)
    {
        current(rule);
        return text.get(rule);
    }

    public static byte[] configurationBytes(Entry rule)
    {
        return configurationText(rule).getBytes(StandardCharsets.UTF_8);
    }

    private static String sha256(byte[] bytes)
    {
        try
        {
            char[] hex = "0123456789abcdef".toCharArray();
            StringBuilder out = new StringBuilder(64);
            for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
                out.append(hex[(b & 255) >>> 4]).append(hex[b & 15]);
            return out.toString();
        }
        catch (NoSuchAlgorithmException ex)
        {
            throw new IllegalStateException("This server requires SHA-256", ex);
        }
    }

    private static void checkDigest(Entry rule, String sha)
    {
        requireState(rule.value("configurationSha256").equals(sha));
    }

    public static void configuration(Entry rule, byte[] actual)
    {
        current(rule);
        requireState(actual != null && actual.length > 0 && actual.length <= 98304);
        checkDigest(rule, sha256(actual));
    }

    public static void configuration(Entry rule, String actualSha256)
    {
        current(rule);
        checkDigest(rule, actualSha256);
    }
}

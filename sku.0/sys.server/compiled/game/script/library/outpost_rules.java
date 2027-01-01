package script.library;

import java.util.Arrays;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * Saved-state gate for three fixed server scripts. The owning migration job
 * records a version only after its change is durable. No menu ever advances
 * a schema, executes a migration or bypasses a previous refusal.
 */
public final class outpost_rules extends script.base_script
{
    private static String slot(String capability)
    {
        switch (capability)
        {
            case "galaxy.structure/1":
            case "galaxy.world/1":
            case "galaxy.terrain/1":
            case "galaxy.atmosphere/1":
                return "world";
            case "galaxy.avatar/1":
            case "galaxy.ability/1":
            case "galaxy.progression/1":
            case "galaxy.discovery/1":
                return "field";
            case "galaxy.schematic/1":
            case "galaxy.resource/1":
                return "tool";
            default:
                return null;
        }
    }

    private static String behavior(String slot)
    {
        if ("world".equals(slot))
            return "outpost.world.directory";
        if ("tool".equals(slot))
            return "outpost.systems.tool_actions";
        return "outpost.systems.field_station";
    }

    /**
     * Return a seal for the exact state seen by this offer. Once a binding
     * exists its old receipts cannot be used after a freeze, upgrade or removal.
     * Migration jobs must independently stop use while replacing saved state.
     */
    public static String seal(obj_id host, Entry action)
    {
        if (action == null)
            return null;
        String slot = slot(action.capability);
        if (slot == null)
            return "unbound";
        if (!isIdValid(host) || !host.isLoaded() || !host.isAuthoritative() || host.isBeingDestroyed())
            return null;
        String key = "outpost.rules." + slot;
        try
        {
            String hours = "world".equals(slot) ? "open" : outpost_world.serviceSeal(host);
            if (hours == null)
                return null;
            if (!hasObjVar(host, key))
                return "unbound|" + hours;
            String[] state = getStringArrayObjVar(host, key);
            String behavior = behavior(slot);
            if (state == null || state.length < 5 || state.length > 69 || !hasScript(host, behavior)
                || !outpost_release.has(state[0], "galaxy.rules/1"))
                return null;
            Entry rule = outpost_release.require(state[0], "galaxy.rules/1");
            if (!rule.fingerprint.equals(state[1]))
                return null;
            int saved = Integer.parseInt(state[4]);
            if (saved < 1 || !Integer.toString(saved).equals(state[4]))
                return null;
            String result = outpost_world.ruleRevision(rule.id, behavior, state[2],
                Arrays.copyOfRange(state, 5, state.length), state[3], saved);
            // Only the read-only directory can display a previous schema.
            if (!"current".equals(result) && !("world".equals(slot)
                && "compatible-reader".equals(rule.value("rollback"))
                && rule.value("migration").equals(result) && saved == rule.integer("savedSchema") - 1))
                return null;
            return rule.id + "/" + rule.fingerprint + "/" + saved + "|" + hours;
        }
        catch (RuntimeException stale)
        {
            return null;
        }
    }
}

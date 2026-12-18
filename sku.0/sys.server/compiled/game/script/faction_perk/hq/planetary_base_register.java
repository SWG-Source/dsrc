package script.faction_perk.hq;

import script.dictionary;
import script.library.gcw;
import script.library.utils;
import script.obj_id;
import script.string_id;

public class planetary_base_register extends script.base_script
{
    private static final String MANAGER = "gcw_player_base";
    private static final String PREFIX = "base_cwdata_manager";
    private static final String BASES = "gcw.bases";
    private static final String CHANGES = "gcw.baseChanges";
    private static final String REMOVALS = "gcw.baseRemovals";
    private static final String QUERY = "gcw.baseQuery";

    public planetary_base_register()
    {
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setControlData(self);
        return SCRIPT_CONTINUE;
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        setControlData(self);
        utils.removeScriptVar(getPlanetByName(getLocation(self).area), gcw.BASE_COUNTS_READY);
        messageTo(self, "performQuery", null, 30.0f, false);
        return SCRIPT_CONTINUE;
    }
    public int OnPreloadComplete(obj_id self) throws InterruptedException
    {
        return SCRIPT_CONTINUE;
    }
    public int performQuery(obj_id self, dictionary params) throws InterruptedException
    {
        // Replay changes by ID, including any deletes still awaiting a cluster lock.
        dictionary changes = new dictionary();
        changes.putAll(getEntries(self, REMOVALS));
        utils.setScriptVar(self, CHANGES, changes);
        utils.setScriptVar(self, QUERY, getClusterWideData(MANAGER, PREFIX + "*", false, self));
        return SCRIPT_CONTINUE;
    }
    private void setControlData(obj_id self) throws InterruptedException
    {
        utils.setScriptVar(getPlanetByName(getLocation(self).area), gcw.GCW_BASE_MANAGER, self);
    }
    public int OnClusterWideDataResponse(obj_id self, String manage_name, String dungeon_name, int request_id, String[] element_name_list, dictionary[] dungeon_datas, int lock_key) throws InterruptedException
    {
        if (!MANAGER.equals(manage_name))
        {
            return SCRIPT_CONTINUE;
        }
        if (dungeon_name.startsWith(PREFIX + "-"))
        {
            String id = dungeon_name.substring(PREFIX.length() + 1);
            dictionary removals = getEntries(self, REMOVALS);
            if (removals.containsKey(id))
            {
                if (lock_key != 0)
                {
                    removeClusterWideData(MANAGER, dungeon_name, lock_key);
                }
                removals.remove(id);
                utils.setScriptVar(self, REMOVALS, removals);
            }
            releaseClusterWideDataLock(MANAGER, lock_key);
            return SCRIPT_CONTINUE;
        }
        if (!(PREFIX + "*").equals(dungeon_name) || !utils.hasScriptVar(self, QUERY) || request_id != utils.getIntScriptVar(self, QUERY))
        {
            return SCRIPT_CONTINUE;
        }
        dictionary bases = new dictionary();
        String scene = getLocation(self).area;
        if (dungeon_datas != null)
        {
            for (dictionary row : dungeon_datas)
            {
                if (scene.equals(row.getString("scene")) && isIdValid(row.getObjId("dungeon_id")))
                {
                    bases.put(row.getObjId("dungeon_id").toString(), row.getInt("faction"));
                }
            }
        }
        dictionary changes = getEntries(self, CHANGES);
        for (Object id : changes.keySet())
        {
            applyChange(bases, (String)id, changes.getInt(id));
        }
        utils.removeScriptVar(self, CHANGES);
        utils.removeScriptVar(self, QUERY);
        publishCounts(self, bases);
        utils.setScriptVar(getPlanetByName(scene), gcw.BASE_COUNTS_READY, true);
        return SCRIPT_CONTINUE;
    }
    private dictionary getEntries(obj_id self, String key) throws InterruptedException
    {
        dictionary entries = utils.getDictionaryScriptVar(self, key);
        return entries == null ? new dictionary() : entries;
    }
    private void applyChange(dictionary bases, String id, int faction)
    {
        if (faction == 0)
        {
            bases.remove(id);
        }
        else
        {
            bases.put(id, faction);
        }
    }
    private void publishCounts(obj_id self, dictionary bases) throws InterruptedException
    {
        int rebel = 0;
        int imperial = 0;
        for (Object id : bases.keySet())
        {
            int faction = bases.getInt(id);
            if (faction == gcw.FACTION_REBEL)
            {
                ++rebel;
            }
            else if (faction == gcw.FACTION_IMPERIAL)
            {
                ++imperial;
            }
        }
        utils.setScriptVar(self, BASES, bases);
        obj_id planet = getPlanetByName(getLocation(self).area);
        utils.setScriptVar(planet, gcw.GCW_BASE_COUNT_REBEL, rebel);
        utils.setScriptVar(planet, gcw.GCW_BASE_COUNT_IMPERIAL, imperial);
    }
    // Serialize competing placements until the construction marker becomes an HQ.
    private static final String RESERVED = "gcw.reservedBaseSlots";
    public int reserveBaseSlot(obj_id self, dictionary params) throws InterruptedException
    {
        dictionary pending = utils.getDictionaryScriptVar(self, RESERVED);
        if (pending == null)
        {
            pending = new dictionary();
        }
        String key = params.getString("slot");
        if (pending.containsKey(key))
        {
            return SCRIPT_CONTINUE;
        }
        String side = params.getString("side");
        obj_id player = params.getObjId("player");
        String error = gcw.getBasePlacementError(getLocation(self).area, side, pending);
        if (error != null)
        {
            sendSystemMessage(player, new string_id("gcw", error));
            return SCRIPT_CONTINUE;
        }
        pending.put(key, side);
        utils.setScriptVar(self, RESERVED, pending);
        if (!messageTo(player, "placeReservedBase", params, 0, false, self, "releaseBaseSlot"))
        {
            releaseBaseSlot(self, params);
        }
        return SCRIPT_CONTINUE;
    }
    public int releaseBaseSlot(obj_id self, dictionary params) throws InterruptedException
    {
        dictionary pending = utils.getDictionaryScriptVar(self, RESERVED);
        if (pending != null)
        {
            pending.remove(params.getString("slot"));
            utils.setScriptVar(self, RESERVED, pending);
        }
        return SCRIPT_CONTINUE;
    }
    public int alterBaseCount(obj_id self, dictionary params) throws InterruptedException
    {
        String id = params.getString("base");
        if (id == null || id.isEmpty())
        {
            return SCRIPT_CONTINUE;
        }
        int faction = params.getInt("delta") > 0 ? params.getInt("faction") : 0;
        if (faction == 0)
        {
            // Cluster auto-removal runs on server exit, not on HQ destruction.
            dictionary removals = getEntries(self, REMOVALS);
            removals.put(id, 0);
            utils.setScriptVar(self, REMOVALS, removals);
            getClusterWideData(MANAGER, PREFIX + "-" + id, true, self);
        }
        if (utils.hasScriptVar(self, QUERY))
        {
            dictionary changes = getEntries(self, CHANGES);
            changes.put(id, faction);
            utils.setScriptVar(self, CHANGES, changes);
        }
        dictionary bases = getEntries(self, BASES);
        applyChange(bases, id, faction);
        publishCounts(self, bases);
        return SCRIPT_CONTINUE;
    }
}

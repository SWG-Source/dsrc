package script.theme_park.dungeon.geonosian_madbio_bunker;

import script.dictionary;
import script.obj_id;
import script.string_id;

public class leaving extends script.base_script
{
    public leaving()
    {
    }
    public static final String MSGS = "dungeon/geonosian_madbio";
    public int OnAboutToReceiveItem(obj_id self, obj_id srcContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        obj_id top = getTopMostContainer(self);
        if (!isPlayer(item))
        {
            return SCRIPT_CONTINUE;
        }
        if (!hasObjVar(item, "gm"))
        {
            String setting = getConfigSetting("Dungeon", "Geonosian");
            if (setting == null || setting.equals("false") || setting.equals("0"))
            {
                string_id locked = new string_id(MSGS, "no_entry");
                sendSystemMessage(item, locked);
                return SCRIPT_OVERRIDE;
            }
            else 
            {
                CustomerServiceLog("DUNGEON_GeonosianBunker", "*Geonosian Entry: " + item + ": " + getName(item) + " has entered the Geonosian Dungeon.");
                attachScript(item, "theme_park.dungeon.geonosian_madbio_bunker.death_script");
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnAboutToLoseItem(obj_id self, obj_id destinationCell, obj_id transferrer, obj_id item) throws InterruptedException
    {
        if (!isPlayer(item))
        {
            return SCRIPT_CONTINUE;
        }
        if (!isIdValid(destinationCell))
        {
            string_id relock = new string_id(MSGS, "relock");
            sendSystemMessage(item, relock);
            clearPlayer(item);
            reLockDoor(transferrer, item);
        }
        return SCRIPT_CONTINUE;
    }
    public int relockDoor(obj_id self, dictionary params) throws InterruptedException
    {
        setObjVar(self, "locked", 1);
        return SCRIPT_CONTINUE;
    }
    public void reLockDoor(obj_id self, obj_id player) throws InterruptedException
    {
        obj_id cave = getTopMostContainer(getSelf());
        // Match the cells with door_lock in geonosian_bunker_spawner.tab.
        String[] rooms = {"transition2", "lab1", "office", "operatingroom1",
                "operatingroom2", "grandcageroom", "largeendcave", "assistant_armory"};
        for (String name : rooms)
        {
            obj_id room = getCellId(cave, name);
            if (isIdValid(room) && permissionsIsAllowed(room, player))
            {
                dictionary params = new dictionary();
                params.put("player", player);
                params.put("room", room);
                messageTo(room, "removeFromList", params, 3, false);
            }
        }
    }
    public void clearPlayer(obj_id player) throws InterruptedException
    {
        if (hasObjVar(player, "geo_lock"))
        {
            removeObjVar(player, "geo_lock");
        }
        if (hasObjVar(player, "biogenic"))
        {
            removeObjVar(player, "biogenic");
        }
        if (hasObjVar(player, "conversation.biogenic_securitytech"))
        {
            removeObjVar(player, "conversation.biogenic_securitytech");
        }
        if (hasObjVar(player, "conversation.biogenic_scientist_human"))
        {
            removeObjVar(player, "conversation.biogenic_scientist_human");
        }
        if (hasObjVar(player, "conversation.biogenic_scientist_geonosian"))
        {
            removeObjVar(player, "conversation.biogenic_scientist_geonosian");
        }
        if (hasObjVar(player, "conversation.biogenic_scientist_generic_03"))
        {
            removeObjVar(player, "conversation.biogenic_scientist_generic_03");
        }
        if (hasObjVar(player, "conversation.biogenic_scientist_generic_02"))
        {
            removeObjVar(player, "conversation.biogenic_scientist_generic_02");
        }
        if (hasObjVar(player, "conversation.biogenic_scientist_generic_01"))
        {
            removeObjVar(player, "conversation.biogenic_scientist_generic_01");
        }
        if (hasObjVar(player, "conversation.biogenic_engineertech"))
        {
            removeObjVar(player, "conversation.biogenic_engineertech");
        }
        if (hasObjVar(player, "conversation.biogenic_crazyguy"))
        {
            removeObjVar(player, "conversation.biogenic_crazyguy");
        }
        if (hasObjVar(player, "conversation.biogenic_construction"))
        {
            removeObjVar(player, "conversation.biogenic_construction");
        }
        if (hasObjVar(player, "conversation.biogenic_assistant"))
        {
            removeObjVar(player, "conversation.biogenic_assistant");
        }
        if (hasScript(player, "theme_park.dungeon.geonosian_madbio_bunker.death_script"))
        {
            detachScript(player, "theme_park.dungeon.geonosian_madbio_bunker.death_script");
        }
        return;
    }
}

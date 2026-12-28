package script.fishing;

import script.library.fishing;
import script.library.fishing_records;
import script.library.minigame;
import script.library.utils;
import script.*;

public class fish extends script.base_script
{
    public fish()
    {
    }
    private static final string_id SID_FILET = new string_id(minigame.STF_FISH, "mnu_filet");
    public static final string_id SID_TROPHY = new string_id(minigame.STF_FISH, "mnu_trophy");
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        obj_id inv = utils.getInventoryContainer(player);
        if (!isIdValid(inv))
        {
            return SCRIPT_CONTINUE;
        }
        if (fishing.isElusiveFishTypeEligible(self))
        {
            mi.addRootMenu(menu_info_types.SERVER_MENU2, new string_id(minigame.STF_FISH, "mnu_record_data"));
        }
        if (utils.isNestedWithin(self, inv))
        {
            obj_id[] contents = getContents(self);
            if (contents != null && contents.length > 0 && !fishing.isElusiveFish(self))
            {
                mi.addRootMenu(menu_info_types.SERVER_MENU1, SID_FILET);
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        obj_id inv = utils.getInventoryContainer(player);
        if (!isIdValid(inv))
        {
            return SCRIPT_CONTINUE;
        }
        if (utils.isNestedWithin(self, inv) && item == menu_info_types.SERVER_MENU1)
        {
            minigame.filetFish(player, self);
        }
        else if (item == menu_info_types.SERVER_MENU2 && fishing.isElusiveFishTypeEligible(self))
        {
            fishing_records.requestGalaxy(player, getStringObjVar(self, minigame.VAR_FISH_NAME));
        }
        return SCRIPT_CONTINUE;
    }
    public int OnOpenedContainer(obj_id self, obj_id who) throws InterruptedException
    {
        if (isPlayer(who) && !isGod(who))
        {
            return SCRIPT_OVERRIDE;
        }
        return SCRIPT_CONTINUE;
    }
    public int OnAboutToLoseItem(obj_id self, obj_id destContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        if (isPlayer(transferer) && !isGod(transferer))
        {
            return SCRIPT_OVERRIDE;
        }
        return SCRIPT_CONTINUE;
    }
    public int OnAboutToReceiveItem(obj_id self, obj_id srcContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        if (isPlayer(transferer) && !isGod(transferer))
        {
            return SCRIPT_OVERRIDE;
        }
        return SCRIPT_CONTINUE;
    }
    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        if (hasObjVar(self, minigame.VAR_FISH_BASE))
        {
            int line = utils.getValidAttributeIndex(names);
            if (line == -1)
            {
                return SCRIPT_CONTINUE;
            }
            if (hasObjVar(self, "fish.record"))
            {
                names[line] = "fish_record_fish_data";
                attribs[line++] = "@fish_record_n:" + getStringObjVar(self, "fish.record");
                if (line >= names.length)
                {
                    return SCRIPT_CONTINUE;
                }
            }
            String type = getStringObjVar(self, minigame.VAR_FISH_NAME);
            if (type != null && !type.equals(""))
            {
                names[line] = "type";
                attribs[line] = "@fish_n:" + type;
                line++;
                if (line >= names.length)
                {
                    return SCRIPT_CONTINUE;
                }
            }
            float length = getFloatObjVar(self, minigame.VAR_FISH_LENGTH);
            if (length > 0.0f)
            {
                names[line] = "length";
                attribs[line] = length + "m";
                line++;
                if (line >= names.length)
                {
                    return SCRIPT_CONTINUE;
                }
                if (minigame.isGiganticFish(type, length) && fishing.isElusiveFishTypeEligible(self))
                {
                    names[line] = "length_genetics";
                    attribs[line++] = "Gigantic";
                    if (line >= names.length)
                    {
                        return SCRIPT_CONTINUE;
                    }
                }
            }
            location loc = getLocationObjVar(self, minigame.VAR_FISH_LOCATION);
            if (loc != null)
            {
                names[line] = "planet";
                attribs[line] = "@planet_n:" + loc.area;
                line++;
                if (line >= names.length)
                {
                    return SCRIPT_CONTINUE;
                }
            }
            if (hasObjVar(self, minigame.VAR_FISH_TIME_STAMP))
            {
                names[line] = "fish_time_caught";
                attribs[line] = getCalendarTimeStringLocal(getIntObjVar(self, minigame.VAR_FISH_TIME_STAMP));
                line++;
                if (line >= names.length)
                {
                    return SCRIPT_CONTINUE;
                }
            }
            if (hasObjVar(self, minigame.VAR_FISH_CATCHER))
            {
                names[line] = "caught_by";
                attribs[line] = getStringObjVar(self, minigame.VAR_FISH_CATCHER);
                line++;
                if (line >= names.length)
                {
                    return SCRIPT_CONTINUE;
                }
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int handleRecordFish(obj_id self, dictionary params) throws InterruptedException
    {
        String pair = params.getString("pair");
        setObjVar(self, "fish.record", pair);
        if (!fishing.isElusiveFish(self))
        {
            setName(self, new string_id("fish_record_n", pair));
        }
        return SCRIPT_CONTINUE;
    }

    public int handleElusiveFish(obj_id self, dictionary params) throws InterruptedException
    {
        if (!fishing.isElusiveFish(self) && params.getString("pair").equals(getStringObjVar(self, minigame.VAR_FISH_NAME)))
        {
            attachScript(self, "fishing.elusive_fish");
        }
        return SCRIPT_CONTINUE;
    }
}

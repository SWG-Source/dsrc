package script.systems.storyteller;

import script.dictionary;
import script.library.ai_lib;
import script.library.config_utils;
import script.library.create;
import script.library.storyteller;
import script.location;
import script.obj_id;
import script.string_id;

// One server-only anchor per Halloween buildout. It owns only its own Storyteller.
public class afflicted_spawner extends script.base_script
{
    private static final String VENDOR = "afflictedStoryteller";
    private static final String REFRESH = "refreshAfflictedStoryteller";

    public int OnAttach(obj_id self) throws InterruptedException
    {
        return OnInitialize(self);
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!hasMessageTo(self, REFRESH))
        {
            messageTo(self, REFRESH, null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    private obj_id currentVendor(obj_id self) throws InterruptedException
    {
        if (hasObjVar(self, VENDOR))
        {
            obj_id vendor = getObjIdObjVar(self, VENDOR);
            if (exists(vendor) && self.equals(getObjIdObjVar(vendor, "objParent")))
            {
                return vendor;
            }
            removeObjVar(self, VENDOR);
        }
        return obj_id.NULL_ID;
    }

    public int refreshAfflictedStoryteller(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id vendor = currentVendor(self);
        if (!storyteller.isAfflictedStorytellerActive() || config_utils.getBooleanConfig("GameServer", "disableAreaSpawners", false))
        {
            removeVendor(self);
        }
        else if (!isIdValid(vendor))
        {
            location here = getLocation(self);
            here.y = getHeightAtLocation(here.x, here.z);
            vendor = create.object("afflicted_storyteller", here);
            if (isIdValid(vendor))
            {
                setObjVar(vendor, "objParent", self);
                setObjVar(self, VENDOR, vendor);
                setName(vendor, new string_id("npc_name", "dressed_zombie_storyteller"));
                setYaw(vendor, getYaw(self));
                ai_lib.setDefaultCalmBehavior(vendor, ai_lib.BEHAVIOR_SENTINEL);
            }
        }
        messageTo(self, REFRESH, null, 5, false);
        return SCRIPT_CONTINUE;
    }

    private void removeVendor(obj_id self) throws InterruptedException
    {
        obj_id vendor = currentVendor(self);
        if (isIdValid(vendor))
        {
            destroyObject(vendor);
            removeObjVar(self, VENDOR);
        }
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        removeVendor(self);
        return SCRIPT_CONTINUE;
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        removeVendor(self);
        return SCRIPT_CONTINUE;
    }
}

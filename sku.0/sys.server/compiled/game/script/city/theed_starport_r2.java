package script.city;

import script.dictionary;
import script.library.create;
import script.library.hue;
import script.library.utils;
import script.obj_id;

public class theed_starport_r2 extends script.base_script
{
    private static final String DROID = "theedStarportR2.droid";
    private static final String ACTIVE = "theedStarportR2.active";

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        utils.setScriptVar(self, ACTIVE, true);
        return populate(self, null);
    }

    private obj_id getDroid(obj_id self) throws InterruptedException
    {
        obj_id droid = utils.getObjIdScriptVar(self, DROID);
        return isIdValid(droid) && exists(droid) && self.equals(utils.getObjIdScriptVar(droid, "spawnedBy")) ? droid : null;
    }

    public int populate(obj_id self, dictionary params) throws InterruptedException
    {
        if (!utils.hasScriptVar(self, ACTIVE) || getDroid(self) != null)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id droid = create.staticObject("r2", getLocation(self));
        if (!isIdValid(droid))
        {
            messageTo(self, "populate", null, 10, false);
            return SCRIPT_CONTINUE;
        }
        utils.setScriptVar(self, DROID, droid);
        setYaw(droid, getYaw(self));
        // Restore the body and dome after droid_setup rolls the colors. Keep its accent.
        hue.setColor(droid, 1, 0);
        hue.setColor(droid, 0, 0);
        create.addDestroyMessage(droid, "populate", 0, self);
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        obj_id droid = getDroid(self);
        utils.removeScriptVar(self, ACTIVE);
        utils.removeScriptVar(self, DROID);
        if (droid != null)
        {
            destroyObject(droid);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        return OnUnloadedFromMemory(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return OnUnloadedFromMemory(self);
    }
}

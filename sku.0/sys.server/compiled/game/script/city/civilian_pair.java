package script.city;

import script.dictionary;
import script.library.create;
import script.library.utils;
import script.location;
import script.obj_id;

// Local buildout marker. Reuse the two-person spacing and mood of city_convo
// without rolling a new roster or attaching social, combat or mission AI.
public class civilian_pair extends script.base_script
{
    private static final String FIRST = "civilianPair.first";
    private static final String SECOND = "civilianPair.second";
    private static final String ACTIVE = "civilianPair.active";

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        utils.setScriptVar(self, ACTIVE, true);
        populate(self);
        return SCRIPT_CONTINUE;
    }

    private obj_id member(obj_id self, String slot) throws InterruptedException
    {
        obj_id actor = utils.getObjIdScriptVar(self, slot);
        return isIdValid(actor) && exists(actor) && self.equals(utils.getObjIdScriptVar(actor, "spawnedBy")) ? actor : null;
    }

    private obj_id ensureMember(obj_id self, String slot, float dz) throws InterruptedException
    {
        obj_id actor = member(self, slot);
        if (actor != null)
        {
            return actor;
        }
        location here = new location(getLocation(self));
        here.z += dz;
        here.y = getHeightAtLocation(here.x, here.z);
        actor = create.staticObject(getStringObjVar(self, slot), here);
        if (!isIdValid(actor))
        {
            return null;
        }
        utils.setScriptVar(self, slot, actor);
        create.addDestroyMessage(actor, "onCivilianGone", 0, self);
        return actor;
    }

    private void populate(obj_id self) throws InterruptedException
    {
        obj_id a = ensureMember(self, FIRST, 0);
        obj_id b = a == null ? null : ensureMember(self, SECOND, 1.1f);
        if (b == null)
        {
            removeMember(self, FIRST);
            removeMember(self, SECOND);
        }
        // city_convo allows ten seconds for the actors to finish loading.
        messageTo(self, "startCivilianConversation", null, 10, false);
    }

    public int startCivilianConversation(obj_id self, dictionary params) throws InterruptedException
    {
        if (!utils.hasScriptVar(self, ACTIVE))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id a = member(self, FIRST);
        obj_id b = member(self, SECOND);
        if (a == null || b == null)
        {
            populate(self);
            return SCRIPT_CONTINUE;
        }
        faceTo(a, b);
        faceTo(b, a);
        setAnimationMood(a, "conversation");
        setAnimationMood(b, "conversation");
        return SCRIPT_CONTINUE;
    }

    public int onCivilianGone(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id gone = params == null ? null : params.getObjId("object");
        if (utils.hasScriptVar(self, ACTIVE) && !isIdNull(gone) &&
            (gone.equals(utils.getObjIdScriptVar(self, FIRST)) || gone.equals(utils.getObjIdScriptVar(self, SECOND))))
        {
            populate(self);
        }
        return SCRIPT_CONTINUE;
    }

    private void removeMember(obj_id self, String slot) throws InterruptedException
    {
        obj_id actor = member(self, slot);
        utils.removeScriptVar(self, slot);
        if (actor != null)
        {
            destroyObject(actor);
        }
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        utils.removeScriptVar(self, ACTIVE);
        removeMember(self, FIRST);
        removeMember(self, SECOND);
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

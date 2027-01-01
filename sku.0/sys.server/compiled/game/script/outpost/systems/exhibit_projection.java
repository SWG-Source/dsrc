package script.outpost.systems;

import script.dictionary;
import script.obj_id;
import script.library.outpost_social_exhibit;

/** Only attached to a transient figure created by the approved gallery board. */
public final class exhibit_projection extends outpost_social_exhibit
{
    public int OnAttach(obj_id self) throws InterruptedException
    {
        return supervise(self) ? SCRIPT_CONTINUE : SCRIPT_OVERRIDE;
    }

    public int outpostCastingCheck(obj_id self, dictionary ignored) throws InterruptedException
    {
        supervise(self);
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        discard(self);
        return SCRIPT_CONTINUE;
    }
}

package script.outpost.personal;

import script.obj_id;
import script.library.outpost_personal_contacts;
import script.library.outpost_personal_probe;

/** A reconnect cannot restore a saved fix and an incap cannot postpone loss of contact. */
public final class pursuit extends script.base_script
{
    private int clear(obj_id hunter) throws InterruptedException
    {
        obj_id[] warrants = getMissionObjects(hunter);
        if (warrants != null)
            for (obj_id m : warrants)
                if (isIdValid(m) && m.isAuthoritative() && outpost_personal_probe.enrolled(m) &&
                    hunter.equals(getMissionHolder(m))) outpost_personal_probe.end(m);
        if (hasObjVar(hunter,"outpost.personalProbe"))
        {
            try { outpost_personal_contacts.lost(getStringObjVar(hunter,"outpost.personalProbe"),hunter); }
            catch (IllegalArgumentException unavailable) { /* A removed permission cannot show a fix. */ }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnLogin(obj_id self) throws InterruptedException { return clear(self); }
    public int OnLogout(obj_id self) throws InterruptedException { return clear(self); }
    public int OnIncapacitated(obj_id self, obj_id source) throws InterruptedException { return clear(self); }
    public int OnDetach(obj_id self) throws InterruptedException { return clear(self); }
}

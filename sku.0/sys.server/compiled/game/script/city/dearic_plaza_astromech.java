package script.city;

import script.library.ai_lib;
import script.library.hue;
import script.obj_id;

public class dearic_plaza_astromech extends script.base_script
{
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setInvulnerable(self, true);
        ai_lib.setDefaultCalmBehavior(self, ai_lib.BEHAVIOR_SENTINEL);
        // Repaint this pair after creature.droid_setup assigns the standard serials.
        hue.setColor(self, 1, 44);
        hue.setColor(self, 2, 41);
        return SCRIPT_CONTINUE;
    }
}

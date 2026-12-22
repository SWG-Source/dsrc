package script.theme_park.dathomir;

import script.library.ai_lib;
import script.library.hue;
import script.obj_id;

public class science_outpost_astromech extends script.base_script
{
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setInvulnerable(self, true);
        ai_lib.setDefaultCalmBehavior(self, ai_lib.BEHAVIOR_SENTINEL);
        // Both astromech palettes use slot 7 for charcoal. The dome keeps its silver base.
        hue.setColor(self, 1, 7);
        hue.setColor(self, 2, 7);
        return SCRIPT_CONTINUE;
    }
}

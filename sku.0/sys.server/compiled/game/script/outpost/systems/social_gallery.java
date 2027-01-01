package script.outpost.systems;

import script.obj_id;
import script.library.outpost_social_gallery;

/** Both registered fighters opt in. A missing or closed gallery cannot affect the native combat result. */
public final class social_gallery extends outpost_social_gallery
{
    public int OnDefenderCombatAction(obj_id self, obj_id attacker, obj_id weapon, int combatResult)
        throws InterruptedException
    {
        try { defend(self, attacker, combatResult); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { /* no feed */ }
        return SCRIPT_CONTINUE;
    }
}

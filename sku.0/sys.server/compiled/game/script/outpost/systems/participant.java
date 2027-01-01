package script.outpost.systems;

import script.dictionary;
import script.menu_info;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_systems;
import script.library.outpost_systems_community;
import script.library.outpost_systems_menu;
import script.library.utils;

/** Opt in on the actual character. A station request alone never changes the character. */
public class participant extends outpost_systems_menu
{
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (!self.equals(player) && isIdValid(player) && isPlayer(player) && utils.hasScriptVar(player, exchange.INVITATION))
            exchange.reviewMenu(self, player, menu);
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == exchange.REVIEW && !self.equals(player) && isIdValid(player) && isPlayer(player))
            exchange.beginReview(self, player);
        return SCRIPT_CONTINUE;
    }

    public int outpostFieldDecision(obj_id self, dictionary data) throws InterruptedException
    {
        Decision choice = accepted(self, data);
        if (choice == null || !"field".equals(choice.action))
            return SCRIPT_CONTINUE;
        Entry e = field_station.station(choice.host, self);
        if (!choice.matches(e, choice.host))
        {
            tell(self, "This station changed or is out of reach. Use it again to review the current action.");
            return SCRIPT_CONTINUE;
        }
        if (field_station.FIT.equals(e.capability))
        {
            boolean fits = outpost_systems.avatar(e.id, self);
            tell(self, fits ? "Your current character matches the fitting profile."
                : "Your body, profession, appearance or equipment differs from this fitting profile.");
        }
        else if (field_station.CREDIT.equals(e.capability))
        {
            boolean known = hasCompletedCollectionSlot(self, e.value("unlock"));
            boolean credited = outpost_systems.progression(e.id, self);
            if (credited)
                tell(self, known ? "This character already has the collection credit." : "Collection credit recorded.");
            else
            {
                int complete = 0;
                for (String slot : e.list("events"))
                    if (hasCompletedCollectionSlot(self, slot))
                        ++complete;
                tell(self, "Credit unavailable. Completed " + complete + " of " + e.integer("cap")
                    + " required goals. Check the prerequisites in your collection journal.");
            }
        }
        else if (field_station.LANDMARK.equals(e.capability))
        {
            boolean known = hasCompletedCollectionSlot(self, e.value("award"));
            obj_id marker = outpost_systems_community.discovery(e.id, self, choice.host);
            if (isIdValid(marker))
                tell(self, known ? "This landmark is already recorded." : "Landmark recorded. Check your datapad and collections.");
            else
                tell(self, known ? "The discovery is credited. A removed waypoint stays removed."
                    : "Discovery incomplete. Check the location, collection prerequisites and free waypoint space.");
        }
        else if (field_station.TRAIN.equals(e.capability))
        {
            boolean queued = outpost_systems.ability(e.id, self, choice.host);
            tell(self, queued ? "Training command queued. Check the combat result."
                : "The attack could not be queued. Check your skill, weapon, target and range.");
        }
        return SCRIPT_CONTINUE;
    }

    public int OnLogout(obj_id self) throws InterruptedException
    {
        forget(self);
        utils.removeScriptVar(self, exchange.INVITATION);
        return SCRIPT_CONTINUE;
    }
}

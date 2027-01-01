package script.outpost.systems;

import script.dictionary;
import script.location;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.city;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.outpost_systems_trade;
import script.library.sui;

/** Install on a registered city hall and the specific hall-owned exhibits under its care. */
public class gallery extends outpost_systems_menu
{
    private static final String SCRIPT = "outpost.systems.gallery";
    private static final int APPOINT = menu_info_types.SERVER_MENU43;
    private static final int REVOKE = menu_info_types.SERVER_MENU44;
    private static final int TURN = menu_info_types.SERVER_MENU45;

    private static Entry installed(obj_id host)
    {
        Entry e = binding(host, "gallery", "galaxy.organization/1");
        return e != null && isObjectPersisted(host) && hasScript(host, SCRIPT)
            && cityExists(e.integer("organization")) ? e : null;
    }

    private static int reconcile(obj_id hall, obj_id outgoing)
    {
        Entry e = installed(hall);
        if (e != null && hall.equals(cityGetCityHall(e.integer("organization"))))
        {
            try
            {
                outpost_systems_trade.retireCurator(e.id, hall, outgoing);
            }
            catch (IllegalStateException failed)
            {
                // An incompatible Outpost ledger must never interrupt the native hall transfer.
                LOG("outpost", "Review the curator ledger on hall " + hall + ". " + failed.getMessage());
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self)
    {
        return reconcile(self, null);
    }

    public int resetVoteTerminal(obj_id self, dictionary data)
    {
        return reconcile(self, null);
    }

    public int setNewMayor(obj_id self, dictionary data)
    {
        obj_id previous = data == null ? null : data.getObjId("ousted_mayor");
        obj_id next = data == null ? null : data.getObjId("mayor");
        return reconcile(self, isIdValid(previous) && isIdValid(next) && !previous.equals(next) ? previous : null);
    }

    private static String room(Entry e, obj_id hall, obj_id exhibit, obj_id player)
    {
        if (e == null || !isIdValid(hall) || !hall.equals(cityGetCityHall(e.integer("organization")))
            || !atConsole(player, exhibit))
            return null;
        Entry h = installed(hall);
        Entry item = installed(exhibit);
        if (h == null || item == null || !e.id.equals(item.id) || !e.id.equals(h.id)
            || getGameObjectType(exhibit) != GOT_misc_furniture || getContainerType(exhibit) != 0
            || !hall.equals(getOwner(exhibit)) || isInSecureTrade(exhibit)
            || hasScript(exhibit, "item.special.nomove") || hasScript(exhibit, "systems.city.city_furniture"))
            return null;
        location here = getLocation(exhibit);
        if (here == null || !isIdValid(here.cell) || !here.cell.equals(getContainedBy(exhibit)))
            return null;
        String zone = getCellName(here.cell);
        return zone != null && !zone.isEmpty() && zone.indexOf('/') == -1
            && here.cell.equals(getCellId(hall, zone)) ? zone : null;
    }

    private static obj_id nominee(obj_id mayor, int cityId) throws InterruptedException
    {
        obj_id citizen = getIntendedTarget(mayor);
        if (!isIdValid(citizen))
            citizen = getLookAtTarget(mayor);
        return isIdValid(citizen) && !mayor.equals(citizen) && atConsole(citizen, mayor)
            && city.isCitizenOfCity(citizen, cityId) && !city.isCityBanned(citizen, cityId) ? citizen : null;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e = installed(self);
        if (e == null || room(e, cityGetCityHall(e.integer("organization")), self, player) == null)
            return SCRIPT_CONTINUE;
        if (player.equals(cityGetLeader(e.integer("organization"))))
        {
            offerMenu(e, self, player, menu, APPOINT, "Appoint selected citizen as curator");
            offerMenu(e, self, player, menu, REVOKE, "End the curator's term");
        }
        else if (city.isCitizenOfCity(player, e.integer("organization")))
            offerMenu(e, self, player, menu, TURN, "Turn exhibit as curator");
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != APPOINT && item != REVOKE && item != TURN)
            return SCRIPT_CONTINUE;
        Entry e = installed(self);
        if (!chose(e, self, player, item))
            return SCRIPT_CONTINUE;
        obj_id hall = cityGetCityHall(e.integer("organization"));
        if (room(e, hall, self, player) == null)
        {
            tell(player, "This exhibit is no longer in reach or eligible for curation.");
            return SCRIPT_CONTINUE;
        }
        dictionary data = new dictionary();
        data.put("exhibit", self);
        data.put("player", player);
        data.put("action", item);
        data.put("pin", e.fingerprint);
        if (!messageTo(hall, "outpostGalleryPanel", data, 0, false))
            tell(player, "The city hall could not be reached.");
        return SCRIPT_CONTINUE;
    }

    public int outpostGalleryPanel(obj_id self, dictionary data) throws InterruptedException
    {
        Entry e = installed(self);
        if (e == null || data == null || !e.fingerprint.equals(data.getString("pin")))
            return SCRIPT_CONTINUE;
        obj_id player = data.getObjId("player");
        obj_id exhibit = data.getObjId("exhibit");
        String zone = room(e, self, exhibit, player);
        if (zone == null)
            return SCRIPT_CONTINUE;
        int cityId = e.integer("organization");
        int action = data.getInt("action");
        int page;
        String decision;
        String context = exhibit + "/" + zone + "/";
        if (action == TURN)
        {
            long term = outpost_systems_trade.curatorTerm(e.id, self, player, zone);
            float yaw = getYaw(exhibit);
            if (term <= 0 || !Float.isFinite(yaw) || yaw == -1f
                || !outpost_systems_trade.organization(e.id, self, player, exhibit, zone, "curator", "arrange-exhibit", term))
            {
                tell(player, "You need an active curator appointment in this room and a rotatable exhibit.");
                return SCRIPT_CONTINUE;
            }
            decision = "rotate";
            context += term + "/" + Float.floatToIntBits(yaw);
            page = numericInput(self, player, "Current angle " + yaw
                + " degrees. Enter the new absolute angle in whole degrees from 0 through 359.",
                "Turn exhibit", "outpostGalleryDecision", 3);
        }
        else if (player.equals(cityGetLeader(cityId)) && action == APPOINT)
        {
            obj_id citizen = nominee(player, cityId);
            if (citizen == null)
            {
                tell(player, "Select a nearby citizen in this room before making an appointment.");
                return SCRIPT_CONTINUE;
            }
            decision = "appoint";
            context += citizen;
            page = numericInput(self, player, "Let " + getFirstName(citizen) + " turn approved exhibits in "
                + zone + ". Enter the term in whole minutes. You can end it here at any time.",
                "Appoint curator", "outpostGalleryDecision", 8);
        }
        else if (player.equals(cityGetLeader(cityId)) && action == REVOKE)
        {
            long term = outpost_systems_trade.appointmentTerm(e.id, self, player);
            if (term <= 0)
            {
                tell(player, "There is no active appointment in this room.");
                return SCRIPT_CONTINUE;
            }
            decision = "revoke";
            context += term;
            page = sui.msgbox(self, player, "End curator term " + term + " in " + zone + " immediately?",
                sui.OK_CANCEL, "End appointment", "outpostGalleryDecision");
        }
        else
            return SCRIPT_CONTINUE;
        if (page >= 0)
            sui.setAssociateRange(player, page, exhibit);
        remember(e, self, player, page, decision, context);
        return SCRIPT_CONTINUE;
    }

    public int outpostGalleryDecision(obj_id self, dictionary data) throws InterruptedException
    {
        obj_id player = data == null ? null : data.getObjId("player");
        Decision action = accepted(player, data);
        Entry e = installed(self);
        if (action == null || !action.matches(e, self))
            return SCRIPT_CONTINUE;
        String[] terms = action.context.split("/", -1);
        if (terms.length < 3)
            return SCRIPT_CONTINUE;
        obj_id exhibit = obj_id.getObjId(Long.parseLong(terms[0]));
        String zone = room(e, self, exhibit, player);
        if (!terms[1].equals(zone))
        {
            tell(player, "The exhibit or room changed. Start again at an approved exhibit.");
            return SCRIPT_CONTINUE;
        }
        if ("appoint".equals(action.action) && terms.length == 3)
        {
            obj_id citizen = nominee(player, e.integer("organization"));
            String input = sui.getInputBoxText(data);
            if (citizen == null || !terms[2].equals(citizen.toString()))
            {
                tell(player, "The selected citizen changed or left the room.");
                return SCRIPT_CONTINUE;
            }
            long until = input != null && input.matches("[1-9][0-9]{0,7}") ? getCalendarTime() + 60L * Long.parseLong(input) : 0;
            if (until <= 0 || until > Integer.MAX_VALUE)
                tell(player, "Enter positive whole minutes within the galaxy calendar.");
            else if (outpost_systems_trade.appoint(e.id, self, player, citizen, zone, "curator",
                "arrange-exhibit", (int)until, "revoke"))
            {
                String expiry = getCalendarTimeStringGMT((int)until) + " GMT";
                tell(player, getFirstName(citizen) + " is curator in " + zone + " until " + expiry + ".");
                tell(citizen, "You can turn approved exhibits in " + zone + " until " + expiry + ".");
            }
            else
                tell(player, "Appointment declined. Check mayor and citizen status and end any current term first.");
        }
        else if ("revoke".equals(action.action) && terms.length == 3)
        {
            long term = Long.parseLong(terms[2]);
            boolean revoked = term > 0 && term == outpost_systems_trade.appointmentTerm(e.id, self, player)
                && outpost_systems_trade.revoke(e.id, self, player, term);
            tell(player, revoked ? "The curator's term has ended." : "Term or mayor changed. Check the current appointment.");
        }
        else if ("rotate".equals(action.action) && terms.length == 4)
        {
            String input = sui.getInputBoxText(data);
            if (input == null || !input.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(input) > 359)
                tell(player, "Enter the whole angle from 0 through 359 degrees.");
            else if (Float.floatToIntBits(getYaw(exhibit)) != Integer.parseInt(terms[3])
                || !outpost_systems_trade.organization(e.id, self, player, exhibit, zone, "curator",
                    "arrange-exhibit", Long.parseLong(terms[2])))
                tell(player, "Appointment or exhibit changed. Review the current angle before trying again.");
            else
                tell(player, setYaw(exhibit, Integer.parseInt(input)) ? "Exhibit turned." : "The exhibit could not turn.");
        }
        return SCRIPT_CONTINUE;
    }
}

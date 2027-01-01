package script.library;

import script.dictionary;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** The counter grant is armed only inside the confirmed native parry path.
 *  The server's two target setters revoke the persistent half on any target
 *  change. The transient half cannot survive a logout or process restart. */
public final class outpost_personal_target extends outpost_personal
{
    private outpost_personal_target() {}
    private static final String GATE = "outpost.ripostePermit";
    private static final String PARRY = "outpost.parryToken";
    private static final String SERIAL = "outpost.parrySequence";
    private static final String MENU = "outpost.parrySelection";

    private static boolean aimed(obj_id actor, obj_id target)
    {
        obj_id look = getLookAtTarget(actor);
        return liveObject(target) && sameId(target,getIntendedTarget(actor)) &&
            (!isIdValid(look) || sameId(look,target)) && pvpCanAttack(actor,target) && canSee(actor,target);
    }

    /** No ability is queued here. The player must select the offer for this individual event. */
    public static void parried(String id, obj_id defender, obj_id attacker) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M108");
        outpost_extension.parryReceiver(rule, attacker, defender);
        playerHere(defender);
        Entry ability = outpost_extension.binding(rule);
        ensure(aimed(defender,attacker) && !isSpaceScene() && hasSkill(defender, ability.value("skill")) &&
            hasCommand(defender, ability.value("action")), "The defender has no eligible counter");
        int now = getGameTime();
        ensure(now > 0, "No active game clock");
        if (hasObjVar(defender,GATE) && utils.hasScriptVar(defender,PARRY))
        {
            String active = utils.getStringScriptVar(defender,PARRY);
            if (active != null && active.startsWith(rule.fingerprint+":"+oid(attacker)+":") &&
                active.equals(getStringObjVar(defender,GATE)))
            {
                String[] prior = active.split(":",-1);
                if (prior.length == 4 && now >= exactLong(prior[2]) &&
                    now-exactLong(prior[2]) < new Terms(rule).number("windowSec")) return;
            }
        }
        long serial = utils.hasScriptVar(defender,SERIAL) ? utils.getLongScriptVar(defender,SERIAL) : 0;
        ensure(serial >= 0 && serial < Long.MAX_VALUE, "Parry event counter exhausted");
        String stamp = rule.fingerprint + ":" + oid(attacker) + ":" + now + ":" + (serial + 1);
        clear(defender);
        ensure(utils.setScriptVar(defender,SERIAL,serial+1) && utils.setScriptVar(defender,PARRY,stamp) &&
            setObjVar(defender,GATE,stamp), "Could not retain this counter");
dictionary event = new dictionary();
        event.put("parry",stamp);
        Terms terms = new Terms(rule);
        if (!messageTo(defender,"outpostCounterExpiry",event,terms.number("windowSec"),false) ||
            !messageTo(defender,"outpostCounterReady",event,0.0f,false)) clear(defender);
    }

    private static void clear(obj_id actor) throws InterruptedException
    {
        if (hasObjVar(actor,GATE)) removeObjVar(actor,GATE);
        utils.removeScriptVar(actor,PARRY);
        if (utils.hasScriptVar(actor,MENU))
        {
            String[] receipt = utils.getStringArrayScriptVar(actor,MENU);
            utils.removeScriptVar(actor,MENU);
            if (receipt != null && receipt.length == 2) forceCloseSUIPage(Integer.parseInt(receipt[1]));
        }
    }

    public static void endWindow(obj_id actor, String event) throws InterruptedException
    {
        if (!liveObject(actor) || !sameId(getSelf(),actor)) return;
        if (event == null || (utils.hasScriptVar(actor,PARRY) &&
            event.equals(utils.getStringScriptVar(actor,PARRY)))) clear(actor);
    }

    private static String window(Entry rule, obj_id actor) throws InterruptedException
    {
        Terms spec = personal(rule, actor);
        if (!hasObjVar(actor,GATE) || !utils.hasScriptVar(actor,PARRY)) return null;
        String ticket = utils.getStringScriptVar(actor,PARRY);
        if (ticket == null || !ticket.equals(getStringObjVar(actor,GATE))) return null;
        String[] parts = ticket.split(":",-1);
        if (parts.length != 4 || !parts[0].equals(rule.fingerprint)) return null;
        long age = getGameTime() - exactLong(parts[2]);
        obj_id opponent = getIntendedTarget(actor);
        if (age < 0 || age >= spec.number("windowSec") || !isIdValid(opponent) ||
            !parts[1].equals(oid(opponent)) || !aimed(actor,opponent)) return null;
        return ticket;
    }

    /** The stock client suppresses radial menus on the player's own character.
     * Instead, the authorized parry posts this prompt to the defender. */
    public static boolean offerCounter(String id, obj_id actor, String event) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M108");
        String ticket = window(rule,actor);
        if (ticket == null || !ticket.equals(event) || utils.hasScriptVar(actor,MENU)) return false;
        String verb = outpost_extension.binding(rule).value("action");
        int page = sui.msgbox(actor,actor,"Use " + verb + " against the opponent you just parried? " +
            "Changing targets cancels this counter.",sui.OK_CANCEL,"Riposte","outpostCounterChoice");
        if (page < 0 || !utils.setScriptVar(actor,MENU,new String[]{ticket,Integer.toString(page)}))
        {
            if (page >= 0) forceCloseSUIPage(page);
            endWindow(actor,event);
            return false;
        }
        return true;
    }

    public static boolean counter(String id, obj_id actor, dictionary response) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M108");
        outpost_extension.authorize(rule,actor);
        if (response == null || !response.isInt("pageId") || !response.isObjId("player") ||
            !sameId(actor,response.getObjId("player")) || !utils.hasScriptVar(actor,MENU)) return false;
        String[] receipt = utils.getStringArrayScriptVar(actor,MENU);
        if (receipt == null || receipt.length != 2 || !receipt[1].equals(Integer.toString(response.getInt("pageId"))))
            return false;
        ensure(utils.removeScriptVar(actor,MENU), "Close the previous counter first");
        String ticket = window(rule,actor);
        obj_id opponent = getIntendedTarget(actor);
        clear(actor);
        if (ticket == null || !ticket.equals(receipt[0]) || sui.getIntButtonPressed(response) != sui.BP_OK)
            return false;
        ensure(!hasObjVar(actor,GATE) && !utils.hasScriptVar(actor,PARRY), "Counter permit was not consumed");
        // The original dispatcher retains the live cooldown, cost, target and weapon checks.
        return outpost_systems.ability(rule.value("binding"),actor,opponent);
    }

/** A trusted command owner can supply extra rejection criteria. In every
     * case the running scene independently resolves cell, floor and clearance. */
    public static location resolveReticle(String id, obj_id actor, location selection, int intersectedFloors,
        boolean nativeClearance) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M109");
        ensure(nativeClearance && intersectedFloors == 1, "Select one unambiguous point");
        return groundPoint(rule, actor, selection);
    }

    private static location groundPoint(Entry rule, obj_id actor, location selection) throws InterruptedException
    {
        Terms terms = personal(rule, actor);
        Entry base = outpost_extension.binding(rule);
        location start = getLocation(actor);
        ensure(!isSpaceScene() && sameCell(start,selection) &&
            hasSkill(actor,base.value("skill")) && hasCommand(actor,base.value("action")),
            "Select one visible point in the current cell");
        double reach = Math.min(terms.number("rangeCm") / 100.0, base.integer("range"));
        float rise = terms.number("riseCm") / 100f;
        // Bound even the initial broad phase by the signed command limits.
        ensure(reach > 0 && separation(start, selection) <= reach + rise, "Aim closer");
        location result = new location(selection);
        result.y = outpost_clearance.ground(actor, result, rise);
        float radius = terms.number("radiusCm") / 100f;
        ensure(validPoint(result) && Math.abs((double)result.y - selection.y) <= rise &&
            separation(start,result) <= reach && outpost_clearance.standing(result,radius) &&
            canSee(actor,result) && sameCell(getLocation(actor), result),
            "The point is outside the approved reach, blocked or ambiguous");
        return result;
    }

    // ClientCommandQueue::determineTargetLoc sends world XYZ, cell ID, cell XYZ.
    // The actor selects the coordinate frame. Never turn a bad coordinate into 0.
    private static location selection(obj_id actor, String params)
    {
        ensure(params != null && params.length() <= 512, "Select a point first");
        String[] parts = params.trim().split(" +");
        ensure(parts.length == 7, "Aim at a valid location");
        long cellId = Long.parseLong(parts[3]);
        location here = getLocation(actor);
        boolean indoor = validPoint(here) && isIdValid(here.cell);
        ensure(validPoint(here) && cellId == (indoor ? here.cell.getValue() : 0L), "The selected cell changed");
        int start = indoor ? 4 : 0;
        float x = Float.parseFloat(parts[start]), y = Float.parseFloat(parts[start+1]), z = Float.parseFloat(parts[start+2]);
        return new location(x,y,z,here.area,here.cell);
    }

    /** Called before either stock rally command creates its trigger object,
     * takes an action cost, broadcasts a rally or applies its cooldown. */
    public static location rally(String id, obj_id actor, String action, String params) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M109");
        Entry binding = outpost_extension.binding(rule);
        ensure(("of_rally_point_off".equals(action) || "of_rally_point_def".equals(action)) &&
            "galaxy.host-m109/1".equals(binding.capability) && action.equals(binding.value("action")) &&
            "of_rally_point".equals(binding.value("cooldown")) && binding.integer("range") <= 100 &&
            id.equals(getStringObjVar(actor,"outpost.personal.ground."+action)), "Choose the installed rally command");
        return groundPoint(rule, actor, selection(actor,params));
    }
}

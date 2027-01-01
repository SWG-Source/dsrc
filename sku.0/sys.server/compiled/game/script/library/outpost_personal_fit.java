package script.library;

import java.util.Arrays;
import script.dictionary;
import script.obj_id;
import script.library.outpost_personal_builds.Fit;
import script.library.outpost_release.Entry;

/** A read-only M095 comparison for a plain wearable in the player's direct
 * inventory. The two native permits are one observation, never timestamps or
 * estimates of the number of changes. A revoked permit cannot be restored by
 * changing back to an identical item, value or arrangement. */
public final class outpost_personal_fit extends outpost_personal
{
    private outpost_personal_fit() {}

    private static final String SELECTOR="outpost.personal.fit";
    private static final String SEQUENCE="outpost.fitSequence";
    private static final String PERMIT="outpost.fitPermit";
    private static final String CANDIDATE="outpost.fitCandidate";
    private static final String PREVIEW="outpost.fitPreview";
    private static final String HOLDER="outpost.fitHolder";
    private static final String SCRIPT="outpost.personal.fit";

    private static void enrolled(Entry rule, obj_id object)
    {
        String key="outpost.extensions."+rule.value("scope");
        ensure(liveObject(object) && hasScript(object,SCRIPT) && rule.id.equals(getStringObjVar(object,SELECTOR))
            && rule.id.equals(getStringObjVar(object,key+".entry"))
            && rule.fingerprint.equals(getStringObjVar(object,key+".pin")),
            "The wearable and player must share this active comparison");
    }

    private static boolean arrangement(obj_id actor, obj_id item, String slot, int cap)
    {
        try
        {
            return outpostFitSingleSlot(actor.getValue(),item.getValue(),slot,cap);
        }
        catch (UnsatisfiedLinkError missing)
        {
            throw new IllegalArgumentException("Native wearable comparisons are unavailable",missing);
        }
    }

    /** A single native arrangement, single empty slot and single additive
     * skill modifier. Never infer compatibility from a missing slot occupant. */
    private static String eligible(Entry rule, Terms terms, obj_id actor, obj_id item) throws InterruptedException
    {
        playerHere(actor);
        enrolled(rule,actor);
        enrolled(rule,item);
        ensure(!sameId(actor,item) && !isPlayer(item) && !utils.isEquipped(item)
            && sameId(getContainedBy(item),utils.getInventoryContainer(actor))
            && !static_item.isSetBonusItem(item) && !reverse_engineering.isPoweredUpItem(item),
            "Use a plain wearable directly in your inventory");
        int type=getGameObjectType(item);
        String[] scripts=getScriptList(item);
        ensure((isGameObjectTypeOf(type,GOT_clothing) || isGameObjectTypeOf(type,GOT_jewelry))
            && scripts!=null && scripts.length==1 && (obj_id.SCRIPT_PREFIX+SCRIPT).equals(scripts[0])
            && canEquipWearable(actor,item), "Wearable has additional effects or is unavailable");
        String stat=terms.string("stat");
        dictionary bonuses=getSkillModBonuses(item);
        ensure(bonuses!=null && bonuses.size()==1 && bonuses.isInt(stat) && bonuses.getInt(stat)>0
            && bonuses.getInt(stat)==getSkillModBonus(item,stat), "Use one additive skill bonus");
        String selected=null;
        int cap=terms.number("cap");
        for (String slot : terms.string("slots").split(","))
        {
            if (!arrangement(actor,item,slot,cap)) continue;
            ensure(selected==null && !isIdValid(getObjectInSlot(actor,slot))
                && canPutInSlot(item,actor,slot)==CEC_SUCCESS, "Use the only empty compatible slot");
            selected=slot;
        }
        ensure(selected!=null,"No eligible empty slot or native bonus cap");
        return selected;
    }

    /** Invoked on the wearable before offering and again before dispatch. */
    public static String comparisonSlot(String id, obj_id item, obj_id actor) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M095");
        return eligible(rule,hosted(rule,item),actor,item);
    }

    private static long nextSerial(obj_id actor)
    {
        long previous=hasObjVar(actor,SEQUENCE)?exactLong(getStringObjVar(actor,SEQUENCE)):0;
        ensure(previous>=0 && previous<Long.MAX_VALUE,"Reconcile comparison sequence");
        String next=Long.toString(previous+1);
        ensure(setObjVar(actor,SEQUENCE,next) && next.equals(getStringObjVar(actor,SEQUENCE)),
            "Could not persist this comparison number");
        return previous+1;
    }

    private static String receipt(Entry rule, obj_id actor, obj_id item, long serial, String slot)
    {
        return rule.fingerprint+":"+outpost_extension.binding(rule).fingerprint+":"+oid(actor)+":"
            +oid(item)+":"+serial+":"+slot;
    }

    private static boolean matches(obj_id host, String key, String ticket)
    {
        return ticket!=null && liveObject(host) && hasObjVar(host,key) && ticket.equals(getStringObjVar(host,key));
    }

    // Transient return address for the item's own transfer or unload event.
    // It can request a close on the original actor only. It confers no rights.
    private static String[] holder(obj_id item) throws InterruptedException
    {
        if (!liveObject(item) || !utils.hasScriptVar(item,HOLDER)) return null;
        String[] record=utils.getStringArrayScriptVar(item,HOLDER);
        return record!=null && record.length==2 ? record : null;
    }

    private static boolean verify(Entry rule, Terms terms, obj_id actor, obj_id item, String slot,
        long serial, String ticket) throws InterruptedException
    {
        boolean current=serial>0 && ticket.equals(receipt(rule,actor,item,serial,slot))
            && Long.toString(serial).equals(getStringObjVar(actor,SEQUENCE))
            && slot.equals(eligible(rule,terms,actor,item))
            && Arrays.equals(new String[]{oid(actor),ticket},holder(item))
            && matches(actor,PERMIT,ticket) && matches(item,CANDIDATE,ticket);
        ensure(current,"The original skill or equipment observation is no longer current");
        return current;
    }

    // Only the script owning this actor's offer can consume it. Never clear
    // the candidate half of a later invitation, including after a transfer.
    private static void revoke(obj_id actor, obj_id item, String ticket) throws InterruptedException
    {
        if (matches(actor,PERMIT,ticket)) removeObjVar(actor,PERMIT);
        if (matches(item,CANDIDATE,ticket)) removeObjVar(item,CANDIDATE);
        if (Arrays.equals(new String[]{oid(actor),ticket},holder(item))) utils.removeScriptVar(item,HOLDER);
    }

    private static String[] pending(obj_id actor) throws InterruptedException
    {
        if (!utils.hasScriptVar(actor,PREVIEW)) return null;
        String[] fields=utils.getStringArrayScriptVar(actor,PREVIEW);
        if (fields==null || fields.length!=11)
        {
            // No page identity can be trusted after a malformed read.
            utils.removeScriptVar(actor,PREVIEW);
            if (hasObjVar(actor,PERMIT)) removeObjVar(actor,PERMIT);
            return null;
        }
        return fields;
    }

    private static String details(Fit values, String slot)
    {
        String diff=(values.delta>0?"+":"")+values.delta;
        return values.stat.replace('_',' ')+" ("+slot.replace('_',' ')+" slot), "+values.before+
            " to "+values.after+" ("+diff+")";
    }

    /** This is cleanup only. It must still work after a host loses its pin or
     * the release is retired. A delayed expiry may only close its own page. */
    public static boolean endComparison(obj_id host, String ticket) throws InterruptedException
    {
        if (!sameId(host,getSelf())) return false;
        if (!isPlayer(host))
        {
            if (ticket!=null) return false;
            String[] address=holder(host);
            utils.removeScriptVar(host,HOLDER);
            if (hasObjVar(host,CANDIDATE)) removeObjVar(host,CANDIDATE);
            if (address!=null)
            {
                obj_id observer=obj_id.getObjId(exactLong(address[0]));
                if (liveObject(observer) && isPlayer(observer) && hasScript(observer,SCRIPT))
                {
                    dictionary close=new dictionary();
                    close.put("ticket",address[1]);
                    messageTo(observer,"outpostFitExpiry",close,0.0f,false);
                }
            }
            return false;
        }
        String[] fields=pending(host);
        if (fields==null || (ticket!=null && !ticket.equals(fields[0])))
        {
            if (fields==null && ticket==null && hasObjVar(host,PERMIT)) removeObjVar(host,PERMIT);
            return false;
        }
        obj_id item=obj_id.getObjId(exactLong(fields[1]));
        ensure(utils.removeScriptVar(host,PREVIEW),"Cannot close the previous comparison");
        revoke(host,item,fields[0]);
        forceCloseSUIPage(Integer.parseInt(fields[5]));
        return true;
    }

    private static boolean fresh(int start, int seconds)
    {
        int now=getGameTime();
        return start>0 && now>=start && (long)now-start<seconds;
    }

    /** Open a new observation only on a server-confirmed inventory selection.
     * Both native erasers are armed before the first displayed stat read. */
    public static void compare(String id, obj_id actor, obj_id item) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M095");
        Terms terms=personal(rule,actor);
        String slot=eligible(rule,terms,actor,item);
        endComparison(actor,null);
        long serial=nextSerial(actor);
        int start=getGameTime(), seconds=terms.number("windowSec");
        String ticket=receipt(rule,actor,item,serial,slot);
        boolean active=false;
        int page=-1;
        try
        {
            ensure(setObjVar(actor,PERMIT,ticket) && setObjVar(item,CANDIDATE,ticket)
                && utils.setScriptVar(item,HOLDER,new String[]{oid(actor),ticket}),
                "Cannot arm a complete equipment observation");
            boolean approved=verify(rule,terms,actor,item,slot,serial,ticket);
            Fit fit=outpost_personal_builds.preview(id,actor,item,slot,serial,serial,approved);
            verify(rule,terms,actor,item,slot,serial,ticket);
            ensure(fresh(start,seconds),"Comparison expired before it could be displayed");
            String message="Projected skill total\n"+details(fit,slot)+
                "\n\nSelect OK to recheck your current gear within "+seconds+
                " seconds. Cancel closes the comparison. Neither choice equips the item.";
            page=sui.msgbox(actor,actor,message,sui.OK_CANCEL,"Compare wearable","outpostFitChoice");
            ensure(page>=0,"Cannot open the equipment comparison");
            String[] fields={ticket,oid(item),slot,Long.toString(serial),Integer.toString(start),Integer.toString(page),
                fit.stat,Integer.toString(fit.before),Integer.toString(fit.after),fit.context,id};
            ensure(utils.setScriptVar(actor,PREVIEW,fields) && Arrays.equals(fields,pending(actor)),
                "Cannot retain the comparison for review");
            dictionary expiry=new dictionary();
            expiry.put("ticket",ticket);
            int remaining=seconds-(getGameTime()-start);
            ensure(remaining>0 && remaining<=seconds && messageTo(actor,"outpostFitExpiry",expiry,remaining,false),
                "Cannot schedule comparison expiry");
            verify(rule,terms,actor,item,slot,serial,ticket);
            active=true;
        }
        finally
        {
            if (!active)
            {
                revoke(actor,item,ticket);
                utils.removeScriptVar(actor,PREVIEW);
                if (page>=0) forceCloseSUIPage(page);
            }
        }
    }

    /** Reconstruct only the server-side observation. The response supplies
     * the actor, page and button, never a stat, receipt, item or slot. */
    public static void review(String id, obj_id actor, dictionary response) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M095");
        Terms terms=personal(rule,actor);
        if (response==null || !response.isObjId("player") || !sameId(actor,response.getObjId("player"))
            || !response.isInt("pageId")) return;
        String[] fields=pending(actor);
        if (fields==null || !Integer.toString(response.getInt("pageId")).equals(fields[5])) return;
        String ticket=fields[0];
        obj_id item=obj_id.getObjId(exactLong(fields[1]));
        ensure(utils.removeScriptVar(actor,PREVIEW),"Comparison was already closed");
        Fit accepted;
        try
        {
            if (sui.getIntButtonPressed(response)!=sui.BP_OK) return;
            int start=Integer.parseInt(fields[4]);
            int duration=terms.number("windowSec");
            ensure(id.equals(fields[10]) && terms.string("stat").equals(fields[6]) &&
                fresh(start,duration), "This comparison has expired");
            String slot=fields[2];
            long serial=exactLong(fields[3]);
            boolean approved=verify(rule,terms,actor,item,slot,serial,ticket);
            accepted=new Fit(Integer.parseInt(fields[7]),Integer.parseInt(fields[8]),fields[6],fields[9]);
            outpost_personal_builds.recheckFit(id,actor,item,slot,serial,serial,approved,accepted);
            verify(rule,terms,actor,item,slot,serial,ticket);
            ensure(fresh(start,duration),"Comparison expired during review");
        }
        finally
        {
            revoke(actor,item,ticket);
        }
        ensure(liveObject(actor) && liveObject(item) && !hasObjVar(actor,PERMIT) && !hasObjVar(item,CANDIDATE),
            "The native observation could not be consumed");
        sendSystemMessage(actor,"Rechecked just now. "+details(accepted,fields[2])+
            ". No equipment changed. Use Compare again after any changes.",null);
    }
}

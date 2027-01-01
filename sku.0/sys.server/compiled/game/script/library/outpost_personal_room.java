package script.library;

import java.util.Arrays;
import java.util.TreeMap;
import script.dictionary;
import script.location;
import script.obj_id;
import script.transform;
import script.vector;
import script.library.outpost_release.Entry;

/** A single enrolled, authoritative room controller serializes the accepted furniture history.
 *  Undo restores the original parent-relative transform under a fresh occupancy check.
 *  Never teleport between rooms and never replace a changed or newly occupied object. */
public final class outpost_personal_room extends outpost_personal
{
    private outpost_personal_room() {}

    private static final String SELECTOR = "outpost.personal.M210";
    private static final String CONTROLLER = "outpost.personal.roomController";
    private static final String OWNER = "outpost.personal.roomOwner";
    private static final String CELL = "outpost.personal.roomCell";

    private static boolean names(obj_id object, String field, obj_id expected)
    {
        return liveObject(object) && hasObjVar(object,field) && sameId(expected,getObjIdObjVar(object,field));
    }

    private static obj_id controller(obj_id cell)
    {
        return liveObject(cell) && hasObjVar(cell,CONTROLLER) ? getObjIdObjVar(cell,CONTROLLER) : null;
    }

    // Only stock player_building calls while the player is the receiver
    // may append a native move. Undo always executes on the controller.
    private static obj_id installation(Entry rule, obj_id host, obj_id actor) throws InterruptedException
    {
        if (sameId(getSelf(),host)) outpost_extension.authorize(rule,host);
        else outpost_extension.roomReceiver(rule,actor,host);
        obj_id cell = getContainedBy(host);
        ensure(isObjectPersisted(host) && isInWorld(host) && hasScript(host,"outpost.personal.room") &&
            rule.id.equals(getStringObjVar(host,SELECTOR)) && names(host,CELL,cell) &&
            sameId(host,controller(cell)) && sameId(cell,getLocation(host).cell) &&
            outpost_extension.binding(rule).value("cell").equals(getCellName(cell)),
            "Use the original installed room controller");
        obj_id house = getContainedBy(cell);
        ensure(liveObject(house) && player_structure.isPlayerStructure(house) &&
            names(host,OWNER,getOwner(house)) && sameId(house,getTopMostContainer(actor)),
            "The controller or home owner has changed");
        return house;
    }

    private static void record(Entry rule, obj_id host, obj_id actor, String[] state) throws InterruptedException
    {
        if (sameId(getSelf(),host))
        {
            write(rule,host,"moves",state);
            return;
        }
        installation(rule,host,actor);
        ensure(state.length >= 2 && state.length <= 34 && "ready".equals(state[1]),
            "Invalid native history transition");
        String[] saved = new String[state.length + 2];
        saved[0] = rule.id;
        saved[1] = rule.fingerprint;
        for (int i=0; i<state.length; ++i)
        {
            ensure(state[i] != null && state[i].length() <= 768,"Oversize move record");
            saved[i+2] = state[i];
        }
        String field = key(rule,"moves");
        ensure(setObjVar(host,field,saved) && Arrays.equals(saved,getStringArrayObjVar(host,field)),
            "Check the room controller before using undo");
        sendDirtyObjectMenuNotification(host);
    }

    private static String encode(transform t)
    {
        ensure(t != null, "No furnishing transform");
        t.validate();
        StringBuilder fields = new StringBuilder();
        for (vector v : new vector[]{t.getLocalFrameI_p(), t.getLocalFrameJ_p(), t.getLocalFrameK_p(), t.getPosition_p()})
        {
            for (float f : new float[]{v.x, v.y, v.z})
            {
                ensure(Float.isFinite(f), "Invalid room transform");
                if (fields.length() > 0) fields.append(',');
                fields.append(Float.toHexString(f));
            }
        }
        return fields.toString();
    }

    private static transform decode(String row)
    {
        String[] parts = row.split(",", -1);
        ensure(parts.length == 12, "Unknown room transform");
        vector[] v = new vector[4];
        for (int i=0; i<4; ++i)
            v[i] = new vector(Float.parseFloat(parts[3*i]), Float.parseFloat(parts[3*i+1]), Float.parseFloat(parts[3*i+2]));
        transform t = new transform(v[0], v[1], v[2], v[3]);
        ensure(row.equals(encode(t)), "The saved transform is invalid");
        return t;
    }

    private static String inspect(Entry rule, obj_id host, obj_id owner, obj_id furniture) throws InterruptedException
    {
        Entry placement = outpost_extension.binding(rule);
        obj_id house = installation(rule,host,owner);
        outpost_items_support.peaceful(owner);
        outpost_items_house.fixture(furniture);
        outpost_items_support.installed(furniture,placement);
        outpost_items_support.matchingTemplate(furniture, placement.value("item"));
        outpost_items_support.room(owner, furniture, true);
        obj_id cell = getLocation(furniture).cell;
        ensure(sameId(getContainedBy(host),cell) && !sameId(host,furniture) && names(furniture,CONTROLLER,host) &&
            sameId(getOwner(house),owner) && sameId(getTopMostContainer(furniture),house) &&
            placement.value("cell").equals(getCellName(cell)) && placement.value("parent").equals("player-house") &&
            placement.value("packing").equals("native-single-item") && placement.integer("cost") == 1 &&
            "rotation-invariant".equals(placement.value("clearance")) &&
            canManipulate(owner, furniture, true, true, travel.MAXIMUM_TERMINAL_DISTANCE, false),
            "Use a movable furnishing in this controller's room");
        // Mirror player_building.isMoveCommandValid without running its
        // destructive painting-controller branch or granting no-trade moves.
        ensure(!hasScript(owner,performance.MUSIC_HEARTBEAT_SCRIPT) && !isPlayer(furniture) && !isMob(furniture) &&
            !hasObjVar(furniture,"paintingId") && !hasObjVar(furniture,"unmoveable") &&
            !hasObjVar(furniture,"noMoveItem") && !hasCondition(furniture,CONDITION_VENDOR) &&
            !(getGameObjectType(house) == GOT_building_factional && hasObjVar(house,"hq")) &&
            player_structure.isAdmin(house,owner) &&
            canManipulateSkipNoTradeCheck(owner,furniture,true,false,0,false),
            "The native furniture command is unavailable");
        if (static_item.isStaticItem(furniture))
        {
            String name = getStaticItemName(furniture);
            ensure(name != null && !name.startsWith("item_publish_gift_magic_painting_"),"Linked painting");
        }
        obj_id[] fixtures = player_structure.getStructureBaseObjects(house);
        if (fixtures != null)
            for (obj_id fixed : fixtures) ensure(!sameId(fixed,furniture),"Fixed building equipment");
        float yaw = getYaw(furniture);
        ensure(Float.isFinite(yaw) && yaw != -1,"Unknown furniture heading");
        outpost_items_support.selected(placement,"rotations",Integer.toString(Math.floorMod(Math.round(yaw),360)));
        transform pose = getTransform_o2p(furniture);
        ensure(pose != null && pose.getLocalFrameJ_p().x == 0 && pose.getLocalFrameJ_p().y == 1 &&
            pose.getLocalFrameJ_p().z == 0 && pose.getLocalFrameI_p().y == 0 && pose.getLocalFrameK_p().y == 0,
            "Only upright furniture translations support undo");
        return oid(cell) + ":" + oid(owner) + ":" + oid(furniture);
    }

    // Seal the other fixed contents as well as the moving item's exact
    // transform. Drops, pickups and alternate tools cannot leave an old
    // approval valid for a different layout. Mobile occupants are checked
    // separately at the original destination on every restore.
    private static String layout(obj_id host, obj_id item)
    {
        obj_id cell = getContainedBy(host);
        obj_id[] contents = getContents(cell);
        ensure(contents != null && contents.length <= 4096,"Room contents are unavailable or too numerous");
        TreeMap<Long,String> fixed = new TreeMap<>();
        boolean found = false;
        for (obj_id o : contents)
        {
            ensure(liveObject(o) && sameId(cell,getContainedBy(o)),"Room contents changed authority");
            if (sameId(o,item)) { found = true; continue; }
            if (isPlayer(o) || isMob(o)) continue;
            float size = getObjectCollisionRadius(o);
            ensure(Float.isFinite(size) && size >= 0,"Unknown room-object clearance");
            fixed.put(o.getValue(),getTemplateName(o) + "|" + Float.toHexString(size) + "|" + encode(getTransform_o2p(o)));
        }
        ensure(found && fixed.containsKey(host.getValue()),"Recheck the controller and item");
        StringBuilder rows = new StringBuilder(oid(cell));
        for (Long key : fixed.keySet()) rows.append('\n').append(key).append('|').append(fixed.get(key));
        return outpost_social.hash(rows.toString());
    }

    /** All returns refer to one room revision. A delayed completion cannot overwrite a later edit. */
    public static final class Move
    {
        private final String identity, before, pin, surroundings;
        private final long revision;
        private final obj_id host;
        private Move(obj_id host, String identity, String before, String pin, long revision, String surroundings)
        {
            this.host = host;
            this.identity = identity;
            this.before = before;
            this.pin = pin;
            this.revision = revision;
            this.surroundings = surroundings;
        }
    }

    private static long serial(String[] data)
    {
        if (data.length == 0) return 0;
        ensure(data.length >= 2 && data.length <= 34, "Room history has invalid length");
        long value = exactLong(data[0]);
        ensure(value > 0, "Invalid room revision");
        return value;
    }

    public static Move beginMove(String id, obj_id host, obj_id owner, obj_id item, long expectedRoomRevision)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M210");
        installation(rule,host,owner);
        String[] data = previous(rule,host,"moves");
        ensure(serial(data) == expectedRoomRevision && (data.length == 0 || data[1].equals("ready")),
            "Reopen this room after resolving any unfinished move");
        String identity = inspect(rule,host,owner,item);
        ensure(isValidInteriorLocation(getLocation(item)),"Unsupported starting position");
        return new Move(host,identity,encode(getTransform_o2p(item)),rule.fingerprint,
            expectedRoomRevision,layout(host,item));
    }

    private static boolean equal(vector a, vector b)
    {
        return a.x == b.x && a.y == b.y && a.z == b.z;
    }

    private static boolean horizontal(transform a, transform b)
    {
        return equal(a.getLocalFrameI_p(),b.getLocalFrameI_p()) &&
            equal(a.getLocalFrameJ_p(),b.getLocalFrameJ_p()) &&
            equal(a.getLocalFrameK_p(),b.getLocalFrameK_p()) &&
            a.getPosition_p().y == b.getPosition_p().y && !equal(a.getPosition_p(),b.getPosition_p());
    }

    /** Capture only the actual, accepted post-move transform of the same item. */
    public static long finishMove(String id, obj_id host, obj_id owner, obj_id item, Move start)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M210");
        Terms terms = new Terms(rule);
        String identity = inspect(rule, host, owner, item);
        String[] old = previous(rule,host,"moves");
        ensure(start != null && sameId(start.host,host) && start.pin.equals(rule.fingerprint) &&
            start.identity.equals(identity) && start.revision == serial(old) &&
            (old.length == 0 || old[1].equals("ready")), "Another furnishing change came first");
        String current = encode(getTransform_o2p(item));
        ensure(horizontal(decode(start.before),decode(current)) && isValidInteriorLocation(getLocation(item)) &&
            start.surroundings.equals(layout(host,item)),"Only a verified horizontal move can be recorded");
        String[] next = new String[Math.min(terms.number("history"),Math.max(0,old.length-2)+1)+2];
        long revision = Math.incrementExact(start.revision);
        next[0] = Long.toString(revision);
        next[1] = "ready";
        next[2] = identity + ":" + start.before + ":" + current + ":" + start.surroundings;
        if (next.length > 3) System.arraycopy(old,2,next,3,next.length-3);
        record(rule,host,owner,next);
        return revision;
    }

    /** One synchronous stock operation. No client may choose the room,
     * controller, pre-move position or revision used for the journal. */
    public static final class NativeEdit
    {
        private final obj_id actor, item, cell, from, to;
        private final String before;
        private Move move;
        private NativeEdit(obj_id actor, obj_id item, obj_id cell, obj_id from, obj_id to)
        {
            this.actor = actor;
            this.item = item;
            this.cell = cell;
            this.from = from;
            this.to = to;
            this.before = encode(getTransform_o2p(item));
        }
    }

    private static Entry receiver(obj_id host, obj_id actor) throws InterruptedException
    {
        ensure(liveObject(host) && hasObjVar(host,SELECTOR),"No room controller");
        Entry rule = outpost_extension.require(getStringObjVar(host,SELECTOR),"M210");
        outpost_extension.roomReceiver(rule,actor,host);
        installation(rule,host,actor);
        return rule;
    }

    /** Called only after native permission checks. An absent, mismatched
     * or unavailable installation must not suppress a stock command. */
    public static NativeEdit beforeNative(obj_id actor, obj_id item, obj_id destinationCell, boolean horizontal)
        throws InterruptedException
    {
        NativeEdit edit = null;
        try
        {
            if (!sameId(actor,getSelf()) || !isIdValid(item)) return null;
            obj_id cell = getContainedBy(item), host = controller(cell);
            obj_id other = isIdValid(destinationCell) && !sameId(cell,destinationCell) ? controller(destinationCell) : null;
            if (!isIdValid(host) && !isIdValid(other)) return null;
            edit = new NativeEdit(actor,item,cell,host,other);
            if (horizontal && isIdValid(host) && names(item,CONTROLLER,host) && sameId(cell,destinationCell))
            {
                Entry rule = receiver(host,actor);
                edit.move = beginMove(rule.id,host,actor,item,serial(previous(rule,host,"moves")));
            }
        }
        catch (RuntimeException unavailable)
        {
            // Keep the ordinary command and invalidate any old menu on a
            // real change. Never infer a pre-move pose from the new one.
        }
        return edit;
    }

    private static void advanceRoom(obj_id host, obj_id actor) throws InterruptedException
    {
        if (!isIdValid(host)) return;
        try
        {
            Entry rule = receiver(host,actor);
            String[] old = previous(rule,host,"moves");
            if (old.length == 0 || !"ready".equals(old[1])) return;
            old[0] = Long.toString(Math.incrementExact(serial(old)));
            record(rule,host,actor,old);
        }
        catch (RuntimeException unavailable)
        {
            LOG("outpost","M210 room revision held for reconciliation on " + host);
        }
    }

    /** Native readback decides whether anything happened. Rotations,
     * height changes, other decorators and bulk restores invalidate an
     * outstanding offer without inventing an owner-authorized undo. */
    public static void afterNative(obj_id actor, obj_id item, NativeEdit edit, boolean accepted)
        throws InterruptedException
    {
        if (edit == null || !sameId(actor,getSelf()) || !sameId(actor,edit.actor) || !sameId(item,edit.item))
            return;
        boolean same = sameId(edit.cell,getContainedBy(item));
        try
        {
            if (same && edit.before.equals(encode(getTransform_o2p(item)))) return;
            if (same && accepted && edit.move != null && sameId(edit.from,controller(edit.cell)))
            {
                Entry rule = receiver(edit.from,actor);
                finishMove(rule.id,edit.from,actor,item,edit.move);
                return;
            }
        }
        catch (RuntimeException unavailable)
        {
            sendSystemMessage(actor,"Furniture changed. Undo was not recorded for this move.",null);
        }
        advanceRoom(edit.from,actor);
        if (!same && !sameId(edit.from,edit.to)) advanceRoom(edit.to,actor);
    }

    public static long roomRevision(String id, obj_id host, obj_id owner) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M210");
        hosted(rule,host);
        installation(rule,host,owner);
        outpost_items_support.room(owner,host,true);
        return serial(previous(rule,host,"moves"));
    }

    public static final class Review
    {
        public final long revision;
        public final boolean interrupted;
        public final obj_id item;
        private Review(long revision, boolean interrupted, obj_id item)
        {
            this.revision = revision;
            this.interrupted = interrupted;
            this.item = item;
        }
    }

    public static Review review(String id, obj_id host, obj_id owner) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id,"M210");
        long revision = roomRevision(id,host,owner);
        String[] state = previous(rule,host,"moves");
        if (state.length < 3) return null;
        ensure(revision == serial(state) && ("ready".equals(state[1]) || "restoring".equals(state[1])),
            "Reconcile this room before proceeding");
        String[] fields = state[2].split(":",-1);
        ensure(fields.length == 6 && fields[0].equals(oid(getContainedBy(host))) && fields[1].equals(oid(owner)),
            "This room or owner has changed");
        return new Review(revision,"restoring".equals(state[1]),obj_id.getObjId(exactLong(fields[2])));
    }

    public static long confirm(String id, obj_id host, obj_id owner, long expected, obj_id item, boolean interrupted)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id,"M210");
        Review actual = review(id,host,owner);
        ensure(actual != null && actual.revision == expected && sameId(actual.item,item) && actual.interrupted == interrupted,
            "Reopen the controller after the latest room change");
        if (interrupted) return reconcileMove(id,host,owner,item,expected);
        return restoreApproved(rule,host,owner,item,expected);
    }

    private static String[] last(Entry rule, obj_id host, obj_id owner, obj_id item,
        String[] state, long expected, String status) throws InterruptedException
    {
        ensure(state.length >= 3 && serial(state) == expected && status.equals(state[1]),
            "Refresh this room's latest accepted move");
        String prefix = inspect(rule, host, owner, item) + ":";
        ensure(state[2].startsWith(prefix), "Another object or owner made this move");
        String[] parts = state[2].substring(prefix.length()).split(":", -1);
        ensure(parts.length == 3 && parts[2].matches("[a-f0-9]{64}"), "Reconcile the previous room history");
        return parts;
    }

    private static boolean clear(obj_id item, transform t, float radius)
    {
        location at = getLocation(item);
        vector p = t.getPosition_p();
        location target = new location(p.x,p.y,p.z,at.area,at.cell);
        if (!isValidInteriorLocation(target) || !outpost_clearance.sphere(target,radius)) return false;
        obj_id[] contents = getContents(at.cell);
        if (contents == null || contents.length > 4096) return false;
        boolean found = false;
        for (obj_id other : contents)
        {
            if (sameId(other,item)) { found=true; continue; }
            if (!liveObject(other)) return false;
            float size = getObjectCollisionRadius(other);
            location pos = getLocation(other);
            if (!Float.isFinite(size) || size < 0 || !sameCell(target,pos) ||
                separation(target,pos) <= radius + size) return false;
        }
        return found;
    }

    private static boolean footprint(Terms policy, obj_id host, obj_id actor, obj_id item, String[] row)
    {
        transform original = decode(row[0]), current = getTransform_o2p(item);
        if (!row[1].equals(encode(current)) || !horizontal(original,current)) return false;
        vector p = original.getPosition_p();
        location here = getLocation(item);
        location target = new location(p.x,p.y,p.z,here.area,here.cell);
        float actual = getObjectCollisionRadius(item), approved = policy.number("radiusCm") / 100f;
        float distance = getDistance(actor,target);
        return Float.isFinite(actual) && actual >= 0 && actual <= approved &&
            distance >= 0 && distance <= travel.MAXIMUM_TERMINAL_DISTANCE && canSee(actor,target) &&
            row[2].equals(layout(host,item)) && clear(item,original,approved);
    }

    /** An external approval cannot override the signed historical layout
     * or native clearance. Only the recorded horizontal position is set. */
    public static long undo(String id, obj_id host, obj_id owner, obj_id item, long expected,
        boolean footprintApproved) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M210");
        ensure(footprintApproved,"A native footprint refusal cannot be overridden");
        return restoreApproved(rule,host,owner,item,expected);
    }

    private static long restoreApproved(Entry rule, obj_id host, obj_id owner, obj_id item, long expected)
        throws InterruptedException
    {
        Terms policy = hosted(rule,host);
        outpost_items_support.room(owner,host,true);
        String[] state = previous(rule,host,"moves");
        String[] last = last(rule,host,owner,item,state,expected,"ready");
        transform original = decode(last[0]);
        ensure(expected < Long.MAX_VALUE && footprint(policy,host,owner,item,last),
            "The former footprint or current furnishing changed");
        state[1] = "restoring";
        write(rule,host,"moves",state);
        vector p = original.getPosition_p();
        location from = getLocation(item);
        location destination = new location(p.x,p.y,p.z,from.area,from.cell);
        session.logActivity(owner,session.ACTIVITY_DECORATE);
        // Re-read the serial and permissions after the durable intent and
        // make the occupied-footprint check the last step before the move.
        String[] locked = previous(rule,host,"moves");
        ensure(Arrays.equals(state,locked) && Arrays.equals(last,last(rule,host,owner,item,locked,expected,"restoring"))
            && footprint(policy,host,owner,item,last),"Refresh this room before restoring the original position");
        setLocation(item,destination);
        long revision = reconcileMove(rule.id,host,owner,item,expected);
        dictionary event = new dictionary();
        event.put("newLoc",destination);
        messageTo(item,"furniture_moved",event,1.0f,false);
        return revision;
    }

    /** A reconnect never issues the move again. Complete or retain the old history by actual readback. */
    public static long reconcileMove(String id, obj_id host, obj_id owner, obj_id item, long expected)
        throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M210");
        hosted(rule,host);
        outpost_items_support.room(owner,host,true);
        String[] state = previous(rule,host,"moves");
        String[] last = last(rule,host,owner,item,state,expected,"restoring");
        String found = encode(getTransform_o2p(item));
        boolean restored = found.equals(last[0]);
        ensure(restored || found.equals(last[1]), "Keep this history locked until the furnishing is reconciled");
        if (restored)
        {
            System.arraycopy(state,3,state,2,state.length - 3);
            state = Arrays.copyOf(state,state.length-1);
        }
        state[0] = Long.toString(Math.incrementExact(expected));
        state[1] = "ready";
        write(rule,host,"moves",state);
        ensure(restored, "The native decoration tool kept the existing position");
        sendDirtyObjectMenuNotification(item);
        return exactLong(state[0]);
    }
}

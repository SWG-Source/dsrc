package script.library;

import java.util.TreeMap;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_social_screen.Form;

/** M178. The installation alone owns the hopper, resource consumption and production clock. */
final class outpost_social_factory extends outpost_social
{
    private static final String ROUTE = "outpost.social.factory.entry";
    private static final String PROTOCOL = "outpost.social.factory.protocol";
    private static final String CALL = "outpost.social.factory.call";

    private outpost_social_factory() {}

    static Book station(Entry e, obj_id host) throws InterruptedException
    {
        Book b = outpost_social_queue.line(e, host, false);
        check(hasObjVar(host, ROUTE) && e.id.equals(getStringObjVar(host, ROUTE))
            && hasObjVar(host, "outpost.social.board.entry")
            && e.id.equals(getStringObjVar(host, "outpost.social.board.entry"))
            && hasScript(host, "outpost.systems.social_board") && hasScript(host, "structure.manufacture.manufacture")
            && utils.hasScriptVar(host, PROTOCOL) && utils.getIntScriptVar(host, PROTOCOL) == 178,
            "Cold-load the paired server and enrolled factory before using this queue");
        return b;
    }

    // Production can outlast a player's connection. Consult real guild and
    // factory permission identities again for each individual unit.
    private static boolean permitted(Book b, obj_id actor) throws InterruptedException
    {
        int guild = outpost_extension.binding(b.rule).integer("owner");
        if (!enrolled(guild, actor) || player_structure.isStructureCondemned(b.host)) return false;
        if (actor.equals(getOwner(b.host))) return true;
        String name = guildGetMemberName(guild, actor);
        return name != null && !name.trim().isEmpty() && !player_structure.isBanned(b.host, name)
            && (player_structure.isPlayerObjIdOnRawList(player_structure.getHopperListRaw(b.host), actor)
                || player_structure.isPlayerObjIdOnRawList(player_structure.getAdminListRaw(b.host), actor));
    }

    private static boolean operator(Book b, obj_id actor) throws InterruptedException
    {
        return b.here(actor) && !player_structure.isStructureCondemned(b.host)
            && !player_structure.isBanned(b.host, actor)
            && (player_structure.canHopper(b.host, actor) || player_structure.isAdmin(b.host, actor));
    }

    private static boolean ready(Book b, obj_id player) throws InterruptedException
    {
        return operator(b, player) && permitted(b, player) && outpost_social_queue.onFloor(b, player);
    }

    private static boolean usable(obj_id plan)
    {
        return live(plan) && getGameObjectType(plan) == GOT_data_manufacturing_schematic
            && getSchematicItemCount(plan) > 0 && getSchematicItemsPerContainer(plan) == 1 && !isInSecureTrade(plan);
    }

    private static String[] plans(Book b, obj_id actor)
    {
        String[][] choices = new String[1][];
        getValidManufactureSchematicsForStation(actor, b.host, choices);
        return choices[0] == null ? new String[0] : choices[0];
    }

    private static boolean offered(Book b, obj_id actor, obj_id plan) throws InterruptedException
    {
        if (!usable(plan) || !utils.isNestedWithin(plan, utils.getPlayerDatapad(actor))) return false;
        for (String choice : plans(b, actor))
            if (choice != null && choice.startsWith(identity(plan) + "*")) return true;
        return false;
    }

    private static boolean loaded(Book b, obj_id plan)
    {
        String current = getManufactureStationSchematic(b.host);
        return current != null && current.startsWith(identity(plan) + "*");
    }

    private static boolean first(Book b, long serial)
    {
        TreeMap<Long, obj_id> wait = outpost_social_queue.waiting(b);
        return serial > 0 && !wait.isEmpty() && wait.firstKey() == serial;
    }

    static long submit(Book b, obj_id actor, obj_id plan) throws InterruptedException
    {
        check(ready(b, actor) && offered(b, actor, plan), "Select an eligible single-output plan from your datapad");
        for (long ticket : outpost_social_queue.waiting(b).keySet())
            if (b.is("plan/" + ticket, plan))
            {
                check(b.is("wait/" + ticket, actor), "Schematic already scheduled");
                return ticket;
            }
        long ticket = outpost_social_queue.enqueue(b, actor);
        b.put("plan/" + ticket, plan);
        b.put("quantity/" + ticket, getSchematicItemCount(plan));
        return b.commit();
    }

    private static String call(Book b, long serial, String operation)
    {
        return b.rule.fingerprint + "/" + b.version + "/" + serial + "/" + operation;
    }

    // The native methods re-enter the factory's own script synchronously.
    // The permission is scoped to this call and never restored from disk.
    private static boolean dispatch(Book b, long serial, String op) throws InterruptedException
    {
        obj_id plan = b.who("plan/" + serial);
        check(!utils.hasScriptVar(b.host, CALL) && utils.setScriptVar(b.host, CALL, call(b, serial, op)),
            "Another operation owns the station");
        try
        {
            switch (op)
            {
                case "load":
                    return transferManufactureSchematicToStation(plan, b.host) && loaded(b, plan);
                case "return":
                    return transferManufactureSchematicToPlayer(b.host, b.who("wait/" + serial));
                case "start":
                    activate(b.host);
                    return isHarvesterActive(b.host) && loaded(b, plan);
                default: return false;
            }
        }
        finally { utils.removeScriptVar(b.host, CALL); }
    }

    static boolean start(Book b, obj_id actor, long serial) throws InterruptedException
    {
        if (!first(b, serial) || !ready(b, actor) || !b.is("wait/" + serial, actor)
            || b.has("phase") || b.has("final") || b.has("cancelling")) return false;
        obj_id plan = b.who("plan/" + serial);
        if (!usable(plan) || getSchematicItemCount(plan) != b.num("quantity/" + serial)) return false;
        if (!b.has("active"))
        {
            if (isHarvesterActive(b.host) || getManufactureStationSchematic(b.host) != null
                || !offered(b, actor, plan)) return false;
            b.put("active", serial);
            b.commit();
            b = station(b.rule, b.host);
        }
        if (b.num("active") != serial) return false;
        if (isHarvesterActive(b.host)) return loaded(b, plan) && b.numOr("started", 0) == serial;
        if (!loaded(b, plan) && (getManufactureStationSchematic(b.host) != null
            || !offered(b, actor, plan) || !dispatch(b, serial, "load"))) return false;
        if (!dispatch(b, serial, "start")) return false;
        b.put("started", serial);
        b.commit();
        return true;
    }

    private static void retire(Book b, long ticket)
    {
        b.rows.remove("wait/" + ticket);
        b.rows.remove("plan/" + ticket);
        b.rows.remove("quantity/" + ticket);
        if (b.numOr("active", 0) == ticket)
        {
            b.rows.remove("active");
            b.rows.remove("started");
            b.rows.remove("cancelling");
            b.rows.remove("final");
        }
        b.put("settled", ticket);
        b.commit();
    }

    static boolean cancel(Book b, obj_id actor, long serial) throws InterruptedException
    {
        if (!b.is("wait/" + serial, actor) || !b.here(actor)) return false;
        if (b.numOr("active", 0) == serial)
        {
            if (b.has("phase") || b.has("final") || !first(b, serial) || !operator(b, actor)) return false;
            obj_id plan = b.who("plan/" + serial);
            if (!usable(plan) || getSchematicItemCount(plan) != b.num("quantity/" + serial)) return false;
            if (!b.has("cancelling"))
            {
                b.put("cancelling", serial);
                b.commit();
                b = station(b.rule, b.host);
            }
            if (isHarvesterActive(b.host)) deactivate(b.host);
            if (isHarvesterActive(b.host) || (loaded(b, plan) && !dispatch(b, serial, "return"))) return false;
            if (getManufactureStationSchematic(b.host) != null || !offered(b, actor, plan)) return false;
        }
        retire(b, serial);
        return true;
    }

    // The last decrement flags the schematic for destruction before the
    // controller reports its delivery. Match recorded identities without
    // treating a retired object as a live plan or grant.
    private static boolean recorded(Book b, String field, obj_id historical)
    {
        return historical != null && historical.getValue() > 0 && b.matches(field, identity(historical));
    }

    /** Private native-to-script call only. A normal board reply cannot set these fields. */
    static boolean transition(obj_id host, String op, obj_id plan, obj_id related, int before) throws InterruptedException
    {
        boolean lastDelivery = "deliver".equals(op) && before == 1;
        if (op == null || before <= 0 || !hasObjVar(host, ROUTE) || (!lastDelivery && !isIdValid(plan))
            || !isIdValid(related))
            return false;
        Entry e = outpost_extension.require(getStringObjVar(host, ROUTE), "M178");
        Book b = station(e, host);
        long ticket = b.numOr("active", 0);
        if (!first(b, ticket) || !recorded(b, "plan/" + ticket, plan) || b.has("final")
            || b.num("quantity/" + ticket) != before) return false;
        obj_id actor = b.who("wait/" + ticket);
        if ("deliver".equals(op))
            return delivered(b, ticket, plan, related, before);
        if (!usable(plan) || getSchematicItemCount(plan) != before) return false;

        if ("return".equals(op) || "start".equals(op) || "load".equals(op))
        {
            if (b.has("phase") || isHarvesterActive(host) || !utils.hasScriptVar(host, CALL)
                || !call(b, ticket, op).equals(utils.getStringScriptVar(host, CALL))) return false;
            if ("return".equals(op))
                return b.numOr("cancelling", 0) == ticket && operator(b, actor)
                    && loaded(b, plan) && related.equals(utils.getPlayerDatapad(actor));
            if (!host.equals(related) || b.has("cancelling") || !ready(b, actor)) return false;
            return "load".equals(op)
                ? getManufactureStationSchematic(host) == null && offered(b, actor, plan)
                : loaded(b, plan);
        }
        if (!host.equals(related) || b.numOr("started", 0) != ticket || b.has("cancelling")
            || !loaded(b, plan) || !isHarvesterActive(host)) return false;
        if ("blocked".equals(op))
        {
            // Native stock returned all reserved components and has not
            // extracted any raw resources. No later order may advance.
            if (!b.matches("phase", "preparing") || !b.witnessed("turn")) return false;
            clearPhase(b);
            b.commit();
            return true;
        }
        Entry pool = outpost_extension.binding(e);
        if (!open(pool, clock()) || !permitted(b, actor) || !hasTriggerVolume(host, pool.value("release")))
            return false;
        switch (op)
        {
            case "make":
                return !b.has("phase");
            case "prepare":
                if (b.has("phase")) return false;
                b.put("phase", "preparing");
                b.put("turn", b.next());
                b.witness("turn");
                b.commit();
                return true;
            case "consume":
                if (!b.matches("phase", "preparing") || !b.witnessed("turn")) return false;
                b.put("phase", "consuming");
                b.commit();
                return true;
            default: return false;
        }
    }

    private static void clearPhase(Book b) throws InterruptedException
    {
        b.rows.remove("phase");
        b.rows.remove("turn");
        utils.removeScriptVar(b.host, b.key + ".active");
    }

    private static boolean delivered(Book b, long ticket, obj_id plan, obj_id output, int before)
        throws InterruptedException
    {
        if (!b.matches("phase", "consuming") || !b.witnessed("turn") || b.has("cancelling")
            || b.numOr("started", 0) != ticket || b.is("output", output) || !live(output)) return false;
        obj_id hopper = getManufactureStationOutputHopper(b.host);
        if (!live(hopper) || !hopper.equals(getContainedBy(output))) return false;
        if (before == 1)
        {
            // The native controller also checked the decrement to zero and
            // isBeingDestroyed. The consumed slot may clear on a later frame.
            if (isHarvesterActive(b.host)) return false;
            b.put("final", ticket);
        }
        else if (!isHarvesterActive(b.host) || !loaded(b, plan) || getSchematicItemCount(plan) != before - 1)
            return false;
        b.put("quantity/" + ticket, before - 1L);
        b.put("output", output);
        clearPhase(b);
        b.commit();
        if (before == 1) messageTo(b.host, "outpostSocialRefresh", null, 0.0f, false);
        return true;
    }

    static boolean finish(Book b, long serial, obj_id consumed, obj_id output)
    {
        if (!first(b, serial) || b.numOr("active", 0) != serial || b.numOr("final", 0) != serial
            || b.numOr("started", 0) != serial || b.has("phase") || b.has("cancelling")
            || b.num("quantity/" + serial) != 0 || !recorded(b, "plan/" + serial, consumed)
            || !recorded(b, "output", output)
            || isHarvesterActive(b.host) || getManufactureStationSchematic(b.host) != null
            || (live(consumed) && getSchematicItemCount(consumed) != 0)) return false;
        retire(b, serial);
        return true;
    }

    static void reconcile(Book b) throws InterruptedException
    {
        long serial = b.numOr("final", 0);
        if (serial > 0)
            outpost_social_queue.finishBatch(b.rule.id, b.host, serial,
                obj_id.getObjId(b.num("plan/" + serial)), obj_id.getObjId(b.num("output")));
    }

    private static String name(String text)
    {
        if (text == null) return "Schematic";
        String clean = text.replaceAll("[^\\p{L}\\p{M}\\p{N} .,()'_-]", "").trim();
        return clean.isEmpty() ? "Schematic" : clean;
    }

    private static String status(Book b, long ticket)
    {
        if (b.numOr("active", 0) != ticket) return first(b, ticket) ? "first in line" : "waiting";
        if (b.has("phase")) return "held for reconciliation";
        if (b.has("final")) return "waiting for the station to clear";
        if (b.has("cancelling")) return "return pending";
        return isHarvesterActive(b.host) ? "running" : "paused";
    }

    static void show(Book b, obj_id actor, Form form, int offset) throws InterruptedException
    {
        TreeMap<Long, obj_id> queue = outpost_social_queue.waiting(b);
        Form rows = new Form();
        int place = 0;
        for (long ticket : queue.keySet())
        {
            ++place;
            if (!b.is("wait/" + ticket, actor)) continue;
            rows.choice("Place " + place + " - ticket " + ticket + " - " + status(b, ticket)
                + " - " + b.get("quantity/" + ticket) + " left", "job/" + ticket);
        }
        boolean available = ready(b, actor);
        if (!available && rows.commands.isEmpty())
        {
            form.prompt = "This queue requires guild membership, factory access and the open service area.";
            return;
        }
        form.prompt = queue.isEmpty() ? "No orders are waiting."
            : "There are " + queue.size() + " orders. The first is " + status(b, queue.firstKey()) + ".";
        if (available && queue.size() < b.amount("limit"))
        {
            int previous = rows.commands.size();
            for (String raw : plans(b, actor))
            {
                if (raw == null || raw.indexOf('*') < 1) continue;
                int star = raw.indexOf('*');
                String number = raw.substring(0, star);
                if (!number.matches("[1-9][0-9]*") || alreadyQueued(b, queue, number)) continue;
                obj_id plan = object(number);
                if (!usable(plan) || !utils.isNestedWithin(plan, utils.getPlayerDatapad(actor))) continue;
                int units = getSchematicItemCount(plan);
                rows.choice("Review " + name(raw.substring(star + 1)) + " - " + units + " units - " + number,
                    "review/" + number + "/" + units);
            }
            if (rows.commands.size() == previous)
                form.prompt += " No additional plans for individual output are available in your datapad.";
            else form.prompt += " Choose one of your tickets or review a plan. Crate output is unavailable here.";
        }
        else if (available) form.prompt += " The line is full.";
        else form.prompt += " New submissions and starts are unavailable.";
        int limit = utils.getIntConfigSetting("GameServer", "suiListLimit");
        if (limit == 0) limit = sui.MAX_ARRAY_SIZE;
        int count = Math.min(limit, sui.MAX_ARRAY_SIZE) - 2;
        if (count < 1)
        {
            form.prompt = "The operator must enable enough menu rows to choose an action and change pages.";
            return;
        }
        if (offset < 0 || offset >= rows.labels.size()) offset = 0;
        if (offset > 0) form.choice("Previous page", "page/" + Math.max(0, offset - count));
        for (int i = offset; i < rows.labels.size() && i - offset < count; ++i)
            form.choice(rows.labels.get(i), rows.commands.get(i));
        if (rows.labels.size() - offset > count) form.choice("Next page", "page/" + (offset + count));
    }

    private static boolean alreadyQueued(Book b, TreeMap<Long,obj_id> queue, String plan)
    {
        for (long ticket : queue.keySet()) if (b.matches("plan/" + ticket, plan)) return true;
        return false;
    }

    private static Form review(Book b, obj_id actor, long number, long quantity) throws InterruptedException
    {
        obj_id plan = obj_id.getObjId(number);
        check(ready(b, actor) && offered(b, actor, plan) && getSchematicItemCount(plan) == quantity,
            "The plan or station changed");
        Form form = new Form();
        form.prompt = "Reserve a place for " + name(getName(plan)) + " (" + number + "), " + quantity
            + " units. Keep the plan in your datapad until you start it. The shared input and output hoppers"
            + " remain accessible to other factory operators.";
        form.choice("Queue this plan", "add/" + number + "/" + quantity);
        form.choice("Back", "page/0");
        return form;
    }

    private static Form details(Book b, obj_id actor, long serial) throws InterruptedException
    {
        check(b.is("wait/" + serial, actor), "Missing ticket");
        Form form = new Form();
        String remaining = b.get("quantity/" + serial);
        form.prompt = "Ticket " + serial + " for plan " + b.get("plan/" + serial) + " is " + status(b, serial)
            + ". Units remaining - " + remaining + ".";
        boolean active = b.numOr("active", 0) == serial;
        if (active && b.has("phase"))
            form.prompt += " A production step is unresolved. Ask the operator to reconcile the factory ledger.";
        else if (!active || !b.has("final"))
        {
            String ticket = "/" + serial + "/" + remaining;
            if (active && !operator(b, actor))
                form.prompt += " Restore your factory access to return this plan.";
            else
            {
                if (first(b, serial) && !b.has("cancelling"))
                {
                    if (isHarvesterActive(b.host) && active) form.choice("Pause production", "pause" + ticket);
                    else if (ready(b, actor))
                    {
                        form.prompt += " Starting uses the shared hopper. Supply the recipe and power first.";
                        form.choice("Start or resume this batch", "start" + ticket);
                    }
                }
                form.choice(active ? "Cancel and recover my plan" : "Leave the queue", "cancel" + ticket);
            }
        }
        form.choice("Back", "page/0");
        return form;
    }

    static Form act(Book b, obj_id actor, String[] fields, long number) throws InterruptedException
    {
        check(b.here(actor), "Return to the factory");
        String op = fields[0], id = b.rule.id;
        if ("page".equals(op))
        {
            Form form = new Form();
            show(b, actor, form, Math.toIntExact(number));
            return form;
        }
        if ("job".equals(op)) return details(b, actor, number);
        check(fields.length == 3, "Missing ticket quantity");
        long count = natural(fields[2]);
        if ("review".equals(op)) return review(b, actor, number, count);
        if ("add".equals(op))
        {
            obj_id plan = obj_id.getObjId(number);
            check(live(plan) && getSchematicItemCount(plan) == count, "The selected order changed");
            long ticket = outpost_social_queue.queueBatch(id, b.host, actor, plan);
            return details(station(b.rule, b.host), actor, ticket);
        }
        check(b.is("wait/" + number, actor) && b.num("quantity/" + number) == count,
            "Refresh the order before changing production");
        String text;
        if ("cancel".equals(op))
            text = outpost_social_queue.cancelBatch(id, b.host, actor, number)
                ? "Order cancelled. The factory is free of this job."
                : "The order is still held. Check access and make room in your datapad before retrying.";
        else if ("pause".equals(op))
        {
            check(b.numOr("active", 0) == number && first(b, number) && !b.has("phase") && !b.has("final")
                && !b.has("cancelling") && operator(b, actor) && loaded(b, b.who("plan/" + number)), "Wrong batch");
            if (isHarvesterActive(b.host)) deactivate(b.host);
            text = isHarvesterActive(b.host) ? "The factory is still running." : "Paused. This batch keeps its place.";
        }
        else if ("start".equals(op))
            text = outpost_social_queue.runBatch(id, b.host, actor, number)
                ? "The station is active. Check this ticket for remaining units and the output hopper for items."
                : "The order is held. Check the plan, queue position, power and hopper before resuming.";
        else throw new IllegalArgumentException("Unknown factory command");
        outpost_systems_menu.tell(actor, text);
        return null;
    }
}

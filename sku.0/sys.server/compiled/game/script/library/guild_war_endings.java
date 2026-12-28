package script.library;

import script.dictionary;
import script.obj_id;
import script.obj_var_list;

/** Serialized on the master guild object, alongside the authoritative war declarations. */
public final class guild_war_endings extends script.base_script
{
    public static final int DECLARE = 1, WITHDRAW = 2, SURRENDER = 3, OFFER = 4, ACCEPT = 5, DISBAND = 6;
    private static final int WEEK = 7 * 24 * 60 * 60;
    private static final String OFFERS = "guildWarOffers";
    private static final String CLOSING = "guildWarClosing";
    private static final String BOOT = "guildWarBootChecked";
    private static final String DECISION = "guild.warDecision";

    private static String key(String prefix, int a, int b)
    {
        return prefix + "." + Math.min(a, b) + "_" + Math.max(a, b);
    }

    private static boolean authoritative(obj_id self)
    {
        return isIdValid(self) && self == getMasterGuildObject() && self.isAuthoritative();
    }

    private static boolean active(int a, int b) throws InterruptedException
    {
        return a > 0 && b > 0 && a != b && guildExists(a) && guildExists(b) &&
                guild.hasDeclaredWarAgainst(a, b) && guild.hasDeclaredWarAgainst(b, a);
    }

    private static int[] offer(obj_id master, int a, int b)
    {
        String path = key(OFFERS, a, b);
        return hasObjVar(master, path) ? getIntArrayObjVar(master, path) : null;
    }

    public static void choose(obj_id actor, int id, int enemy) throws InterruptedException
    {
        obj_id master = getMasterGuildObject();
        if (!isIdValid(master) || !active(id, enemy) || !guild.hasGuildPermission(id, actor, guild.GUILD_PERMISSION_WAR))
            return;
        int[] pending = offer(master, id, enemy);
        if (pending != null && (pending.length != 3 ||
            !((pending[0] == id && pending[1] == enemy) || (pending[0] == enemy && pending[1] == id))))
            return;
        int other = pending == null ? OFFER : pending[0] == enemy ? ACCEPT : 0;
        String[] options = other == 0 ? new String[]{"Surrender"} :
                new String[]{"Surrender", other == OFFER ? "Offer truce" : "Accept truce"};
        String prompt = "War with " + guildGetName(enemy) + ". Surrender ends the war immediately.";
        if (other == 0)
            prompt += "\nYour guild has already offered a truce. An offer cannot be withdrawn.";
        else if (other == OFFER)
            prompt += "\nAn offer cannot be withdrawn. Without acceptance the war ends on the first restart after seven days.";
        else
            prompt += "\nThe other guild offered a truce. Acceptance ends the war immediately.";
        int pid = sui.listbox(actor, actor, prompt, sui.OK_CANCEL, guild.STR_GUILD_ENEMIES_TITLE,
                options, "onGuildWarDecision", true, false);
        if (pid >= 0)
        {
            utils.setScriptVar(actor, DECISION, new int[]{id, enemy, other, guild_war_tables.revision(master)});
            guild.setWindowPid(actor, pid);
        }
    }

    public static void respond(obj_id self, dictionary params) throws InterruptedException
    {
        int[] choice = utils.getIntArrayScriptVar(self, DECISION);
        if (params == null || self != params.getObjId("player") || !guild.hasWindowPid(self) ||
            guild.getWindowPid(self) != params.getInt("pageId") || choice == null || choice.length != 4)
            return;
        utils.removeScriptVar(self, DECISION);
        guild.removeWindowPid(self);
        if (sui.getIntButtonPressed(params) != sui.BP_OK || getGuildId(self) != choice[0])
            return;
        int row = sui.getListboxSelectedRow(params);
        if (row == 0 || (row == 1 && choice[2] != 0))
        {
            request(self, choice[0], choice[1], row == 0 ? SURRENDER : choice[2], choice[3]);
            guild.showGuildEnemies(self);
        }
    }

    public static int currentRevision()
    {
        obj_id master = getMasterGuildObject();
        return isIdValid(master) ? guild_war_tables.revision(master) : -1;
    }

    public static void request(obj_id actor, int id, int enemy, int action, int revision)
    {
        obj_id master = getMasterGuildObject();
        if (!isIdValid(master) || !isIdValid(actor))
            return;
        dictionary params = new dictionary();
        params.put("actor", actor);
        params.put("id", id);
        params.put("enemy", enemy);
        params.put("action", action);
        // A replacement challenge can point in the same direction as the one shown.
        // Let the master compare the revision from the page with its history.
        params.put("revision", revision);
        messageTo(master, "requestGuildWarChange", params, 0, false);
    }

    public static void handle(obj_id self, dictionary params) throws InterruptedException
    {
        if (!authoritative(self) || params == null)
            return;
        int id = params.getInt("id"), enemy = params.getInt("enemy"), action = params.getInt("action");
        obj_id actor = params.getObjId("actor");
        if (id <= 0 || !guildExists(id) || !isIdValid(actor))
            return;
        // The player callback is never the authority for either membership or permission.
        int bit = action == DISBAND ? guild.GUILD_PERMISSION_DISBAND : guild.GUILD_PERMISSION_WAR;
        if (!guild.hasGuildPermission(id, actor, bit | guild.GUILD_PERMISSION_MEMBER))
            return;
        if (action == DISBAND)
        {
            guild.disband(id, actor);
            return;
        }
        if (enemy <= 0 || enemy == id || !guildExists(enemy) || hasObjVar(self, key(CLOSING, id, enemy)))
            return;
        // A delayed challenge or withdrawal must not reopen or alter a later war.
        if (!(params.get("revision") instanceof Integer) ||
                !guild_war_tables.sameWar(self, id, enemy, params.getInt("revision")))
            return;
        boolean declared = guild.hasDeclaredWarAgainst(id, enemy);
        boolean mutual = declared && guild.hasDeclaredWarAgainst(enemy, id);
        if (action == DECLARE && !declared)
        {
            guildSetEnemy(id, enemy);
            return;
        }
        // A unilateral challenge may still be withdrawn. Never convert an active war to a challenge.
        if (action == WITHDRAW && declared && !mutual)
        {
            guildRemoveEnemy(id, enemy);
            return;
        }
        if (!mutual)
            return;
        int[] pending = offer(self, id, enemy);
        if (action == OFFER && pending == null)
        {
            if (setObjVar(self, key(OFFERS, id, enemy), new int[]{id, enemy, getCalendarTime()}))
            {
                guild.GuildLog(id, "offerTruce", actor, null, "Offered truce to " + enemy);
                notifyGuilds(id, enemy, guildGetName(id) + " offered a truce to " + guildGetName(enemy) + ".");
            }
        }
        else if (action == ACCEPT && pending != null && pending.length == 3 && pending[0] == enemy && pending[1] == id)
            end(self, enemy, id, guildGetName(enemy) + " offered truce - accepted",
                    guildGetName(id) + " accepted the truce offered by " + guildGetName(enemy) + ".");
        else if (action == SURRENDER)
            end(self, id, enemy, guildGetName(id) + " surrendered",
                    guildGetName(id) + " surrendered to " + guildGetName(enemy) + ".");
    }

    private static void notifyGuilds(int a, int b, String message) throws InterruptedException
    {
        String prefix = getGameChatCode() + "." + getGalaxyName() + ".guild.";
        chatSendToRoom(prefix + a + ".GuildWar", message, null);
        chatSendToRoom(prefix + b + ".GuildWar", message, null);
    }

    private static void end(obj_id self, int a, int b, String status, String notice) throws InterruptedException
    {
        if (!active(a, b) || hasObjVar(self, key(CLOSING, a, b)) ||
                !setObjVar(self, key(CLOSING, a, b), new int[]{a, b}))
            return;
        String[] row = guild_war_tables.snapshot(a, b, status);
        int index = guild_war_tables.nativeIndex(self);
        // One removal ends mutual hostility. The native enemy cache is rebuilt on the next update.
        // Removing the reverse edge in the same frame duplicates history and can restore old counts.
        guildRemoveEnemy(a, b);
        guild_war_tables.remember(self, a, b, row, index);
        if (notice != null)
            notifyGuilds(a, b, notice);
        removeObjVar(self, key(OFFERS, a, b));
        dictionary cleanup = new dictionary();
        cleanup.put("id", a);
        cleanup.put("enemy", b);
        messageTo(self, "finishGuildWarCleanup", cleanup, 1, false);
    }

    public static void cleanup(obj_id self, int a, int b) throws InterruptedException
    {
        if (!authoritative(self))
            return;
        String path = key(CLOSING, a, b);
        int[] pair = getIntArrayObjVar(self, path);
        if (pair == null || pair.length != 2 || pair[0] != a || pair[1] != b)
            return;
        if (guildExists(a) && guildExists(b))
        {
            if (!guild.hasDeclaredWarAgainst(a, b) && guild.hasDeclaredWarAgainst(b, a))
                guildRemoveEnemy(b, a);
            else if (active(a, b))
                LOG("guildWar", "Enemy cache still contains both declarations for " + a + " and " + b);
        }
        removeObjVar(self, path);
    }

    // Called before native disband removes the guild name needed by the historical status.
    public static void beforeDisband(int id) throws InterruptedException
    {
        obj_id master = getMasterGuildObject();
        if (!authoritative(master))
            return;
        int[] enemies = guildGetEnemies(id);
        if (enemies == null)
            return;
        for (int enemy : enemies)
        {
            if (!active(id, enemy) || hasObjVar(master, key(CLOSING, id, enemy)))
                continue;
            guild_war_tables.remember(master, id, enemy, guild_war_tables.snapshot(id, enemy, guildGetName(id) + " disbanded"),
                    guild_war_tables.nativeIndex(master));
            notifyGuilds(id, enemy, guildGetName(id) + " disbanded, ending its war with " + guildGetName(enemy) + ".");
            removeObjVar(master, key(OFFERS, id, enemy));
        }
    }

    public static void startup(obj_id self) throws InterruptedException
    {
        if (!authoritative(self) || utils.hasLocalVar(self, BOOT))
            return;
        utils.setLocalVar(self, BOOT, true);
        obj_var_list closing = getObjVarList(self, CLOSING);
        if (closing != null)
            for (int i = closing.getNumItems() - 1; i >= 0; --i)
            {
                String path = CLOSING + "." + closing.getObjVar(i).getName();
                int[] pair = getIntArrayObjVar(self, path);
                if (pair != null && pair.length == 2)
                    cleanup(self, pair[0], pair[1]);
            }
        // Only the master startup path may expire an offer. No timer or regular update does so.
        obj_var_list offers = getObjVarList(self, OFFERS);
        if (offers == null)
            return;
        int now = getCalendarTime();
        for (int i = offers.getNumItems() - 1; i >= 0; --i)
        {
            String path = OFFERS + "." + offers.getObjVar(i).getName();
            int[] item = getIntArrayObjVar(self, path);
            if (item == null || item.length != 3 || !path.equals(key(OFFERS, item[0], item[1])) || item[2] <= 0)
                continue;
            if (!active(item[0], item[1]))
                removeObjVar(self, path);
            else if ((long)now - item[2] >= WEEK)
                end(self, item[0], item[1], guildGetName(item[0]) + " offered truce - expired", null);
        }
    }

    public static obj_var_list offers(obj_id master)
    {
        return getObjVarList(master, OFFERS);
    }

    public static int[] readOffer(obj_id master, String item)
    {
        return getIntArrayObjVar(master, OFFERS + "." + item);
    }
}

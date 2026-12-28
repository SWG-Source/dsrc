package script.library;

import script.dictionary;
import script.obj_id;
import script.string_id;

/** Player-side pages. Only the master guild object can change a pairing. */
public class guild_squad_ui extends script.base_script
{
    private static final String TITLE = "@guild:menu_squad_pvp";
    private static final String HANDLER = "onGuildSquadPvpResponse";
    private static final String STATE = "guildSquadPvpUi";
    private static final String MENU_GUILD = "guildSquadPvpMenuGuild";
    // Same order as the matchup bits in guild_squad_pvp.
    private static final String[] PAIRS = { "A vs B", "A vs C", "A vs D", "B vs C", "B vs D", "C vs D" };
    private static final string_id NO_PERMISSION = new string_id("guild", "guild_no_permission_operation");

    // Only a previously requested association device menu can have a stale client entry.
    public static boolean rememberMenu(obj_id player, int guildId) throws InterruptedException
    {
        boolean member = guild_squad_pvp.isMember(guildId, player);
        utils.setScriptVar(player, MENU_GUILD, member ? guildId : 0);
        return member;
    }

    public static void refreshMembership(obj_id player, dictionary change) throws InterruptedException
    {
        dictionary state = utils.getDictionaryScriptVar(player, STATE);
        boolean cached = utils.hasScriptVar(player, MENU_GUILD);
        if (state == null && !cached)
            return;
        int guildId = getGuildId(player);
        if (!guild_squad_pvp.isMember(guildId, player))
            guildId = 0;
        if (state != null && state.getInt("guildId") != guildId)
            clear(player);
        else if (state != null && state.containsKey("pageId"))
        {
            // A toggle notice can arrive before the local replica. Only the master supplies the new page.
            int revision = state.getInt("revision");
            boolean newer = change != null && change.getInt("squadGuildId") == guildId &&
                change.getInt("squadRevision") > revision;
            if (newer || guild_squad_pvp.hasNewerSettings(guildId, revision))
                open(player);
        }
        if (!cached || utils.getIntScriptVar(player, MENU_GUILD) == guildId)
            return;
        utils.removeScriptVar(player, MENU_GUILD);
        obj_id pad = utils.getPlayerDatapad(player);
        obj_id[] items = isIdValid(pad) ? getContents(pad) : null;
        if (items != null)
            for (obj_id item : items)
                if (isIdValid(item) && guild.STR_GUILD_REMOTE_DEVICE.equals(getTemplateName(item)))
                    sendDirtyObjectMenuNotification(item);
    }

    // Set Rank changes do not change a member's squad ranks or trigger the roster callback.
    public static void rankChanged(obj_id player, int guildId, boolean expected) throws InterruptedException
    {
        dictionary params = new dictionary();
        params.put("guildId", guildId);
        params.put("expected", expected);
        params.put("attempt", 0);
        messageTo(player, "refreshGuildSquadAccess", params, 1, false);
    }

    public static void refreshAccess(obj_id player, dictionary params) throws InterruptedException
    {
        dictionary state = utils.getDictionaryScriptVar(player, STATE);
        if (state == null || params == null)
            return;
        int guildId = state.getInt("guildId");
        if (guildId != params.getInt("guildId") || guildId != getGuildId(player) || !guild_squad_pvp.isMember(guildId, player))
            return;
        // As with guild war permissions, allow the roster to replicate before redrawing.
        boolean edit = guild_squad_pvp.canEdit(guildId, player);
        if (edit != params.getBoolean("expected") && params.getInt("attempt") < 10)
        {
            params.put("attempt", params.getInt("attempt") + 1);
            messageTo(player, "refreshGuildSquadAccess", params, 1, false);
        }
        else if (state.containsKey("pageId") && state.getBoolean("edit") != edit)
            open(player);
    }

    public static void clear(obj_id player) throws InterruptedException
    {
        dictionary state = utils.getDictionaryScriptVar(player, STATE);
        utils.removeScriptVar(player, STATE);
        if (state != null && state.containsKey("pageId"))
            forceCloseSUIPage(state.getInt("pageId"));
    }

    public static void open(obj_id player) throws InterruptedException
    {
        clear(player);
        int guildId = getGuildId(player);
        if (!guild_squad_pvp.isMember(guildId, player))
        {
            sendSystemMessage(player, new string_id("base_player", "guildremove_not_in_guild"));
            return;
        }
        request(player, guildId, -1, guild_squad_pvp.VIEW, -1);
    }

    private static void request(obj_id player, int guildId, int pair, int action, int revision) throws InterruptedException
    {
        // A second open supersedes an in-flight reply, including one from a former guild.
        dictionary pending = new dictionary();
        int nonce = rand(1, Integer.MAX_VALUE - 1);
        pending.put("nonce", nonce);
        pending.put("guildId", guildId);
        utils.setScriptVar(player, STATE, pending);
        if (!guild_squad_pvp.request(player, guildId, pair, action, revision, nonce))
        {
            utils.removeScriptVar(player, STATE);
            unavailable(player);
        }
    }

    private static void unavailable(obj_id player) throws InterruptedException
    {
        sendSystemMessageTestingOnly(player, "Guild Squad PvP settings are unavailable. Please try again.");
    }

    private static boolean validSnapshot(dictionary state)
    {
        if (!(state.get("revision") instanceof Integer) || state.getInt("revision") < 0)
            return false;
        for (String key : new String[] { "enabled", "mode", "left", "right" })
        {
            int[] values = state.getIntArray(key);
            if (values == null || values.length != PAIRS.length)
                return false;
        }
        for (int i = 0; i < PAIRS.length; ++i)
        {
            int enabled = state.getIntArray("enabled")[i];
            int mode = state.getIntArray("mode")[i];
            if ((enabled != 0 && enabled != 1) ||
                (mode != 0 && mode != guild_squad_pvp.SCORE && mode != guild_squad_pvp.KILLS) ||
                state.getIntArray("left")[i] < 0 || state.getIntArray("right")[i] < 0)
                return false;
        }
        return true;
    }

    private static String describe(dictionary state, int pair)
    {
        String label = PAIRS[pair] + (state.getIntArray("enabled")[pair] == 1 ? "   On" : "   Off");
        int mode = state.getIntArray("mode")[pair];
        if (mode == 0)
            return label + "   Tracking unset";
        return label + (mode == guild_squad_pvp.SCORE ? "   Score " : "   Kills ") +
            state.getIntArray("left")[pair] + " - " + state.getIntArray("right")[pair];
    }

    private static void remember(obj_id player, dictionary state, int pageId, int pair, boolean confirm) throws InterruptedException
    {
        if (pageId < 0)
        {
            unavailable(player);
            return;
        }
        state.put("pageId", pageId);
        state.put("pair", pair);
        state.put("confirm", confirm);
        utils.setScriptVar(player, STATE, state);
    }

    public static void show(obj_id player, dictionary reply) throws InterruptedException
    {
        dictionary pending = utils.getDictionaryScriptVar(player, STATE);
        if (reply == null || pending == null || pending.containsKey("pageId") ||
            reply.getInt("nonce") != pending.getInt("nonce") || reply.getInt("guildId") != pending.getInt("guildId"))
            return;
        utils.removeScriptVar(player, STATE);
        int guildId = pending.getInt("guildId");
        int status = reply.getInt("status");
        if (guildId != getGuildId(player) || !guild_squad_pvp.isMember(guildId, player) || status == guild_squad_pvp.DENIED)
        {
            sendSystemMessage(player, NO_PERMISSION);
            return;
        }
        if (!(reply.get("status") instanceof Integer) ||
            (status != guild_squad_pvp.OK && status != guild_squad_pvp.STALE) || !validSnapshot(reply))
        {
            unavailable(player);
            return;
        }
        boolean edit = guild_squad_pvp.canEdit(guildId, player);
        reply.put("edit", edit);
        String prompt = edit ? "Select a squad pairing to change its settings." : "You need Set Rank to change these settings.";
        if (status == guild_squad_pvp.STALE)
            prompt = "Settings changed. Your change was not applied. " + prompt;
        String[] rows = new String[PAIRS.length];
        for (int pair = 0; pair < rows.length; ++pair)
            rows[pair] = describe(reply, pair);
        int page = sui.listbox(player, player, prompt, edit ? sui.OK_CANCEL : sui.OK_ONLY, TITLE, rows, HANDLER, true, false);
        remember(player, reply, page, -1, false);
    }

    public static void respond(obj_id player, dictionary params) throws InterruptedException
    {
        dictionary state = utils.getDictionaryScriptVar(player, STATE);
        if (params == null || state == null || !state.containsKey("pageId") || params.getObjId("player") != player ||
            !(params.get("pageId") instanceof Integer) || params.getInt("pageId") != state.getInt("pageId"))
            return;
        // Consume this page before doing anything else. Guild, pairing, mode, and revision come from the server.
        utils.removeScriptVar(player, STATE);
        if (sui.getIntButtonPressed(params) != sui.BP_OK || !state.getBoolean("edit"))
            return;
        int guildId = state.getInt("guildId");
        if (getGuildId(player) != guildId || !guild_squad_pvp.canEdit(guildId, player))
        {
            sendSystemMessage(player, NO_PERMISSION);
            return;
        }
        int pair = state.getInt("pair");
        if (state.getBoolean("confirm"))
        {
            request(player, guildId, pair, guild_squad_pvp.RESET, state.getInt("revision"));
            return;
        }
        int row = sui.getListboxSelectedRow(params);
        if (pair == -1)
        {
            if (row < 0 || row >= PAIRS.length)
                return;
            boolean enabled = state.getIntArray("enabled")[row] == 1;
            String[] options = { enabled ? "Disable PvP" : "Enable PvP", "Track score", "Track kills", "Reset counts" };
            int page = sui.listbox(player, player, describe(state, row), sui.OK_CANCEL, TITLE, options, HANDLER, true, false);
            remember(player, state, page, row, false);
            return;
        }
        if (row == 3)
        {
            String prompt = "Reset score and kill counts for both squads in " + PAIRS[pair] + "?";
            int page = sui.msgbox(player, player, prompt, sui.YES_NO, TITLE, sui.MSG_NORMAL, HANDLER);
            remember(player, state, page, pair, true);
            return;
        }
        int[] actions = {
            state.getIntArray("enabled")[pair] == 1 ? guild_squad_pvp.DISABLE : guild_squad_pvp.ENABLE,
            guild_squad_pvp.SCORE, guild_squad_pvp.KILLS
        };
        if (row >= 0 && row < actions.length)
            request(player, guildId, pair, actions[row], state.getInt("revision"));
    }
}

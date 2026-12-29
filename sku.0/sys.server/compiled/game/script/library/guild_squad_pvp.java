package script.library;

import script.dictionary;
import script.obj_id;
import script.obj_var_list;

/** Guild squad settings and counts, stored on the master guild object. */
public class guild_squad_pvp extends script.base_script
{
    public static final int VIEW = 0, ENABLE = 1, DISABLE = 2, SCORE = 3, KILLS = 4, RESET = 5;
    public static final int OK = 0, STALE = 1, DENIED = 2, INVALID = 3;

    private static final String ROOT = "guildSquadPvp";
    private static final int PAIRS = 6; // AB, AC, AD, BC, BD, CD

    // One atomic record per guild. No pair is active and no tracking mode is selected initially.
    // Each row retains score and kill totals separately so changing the display never resets a count.
    private static final int REVISION = 0, ENABLED = 1, ROWS = 2;
    private static final int MODE = 0, SCORE_LEFT = 1, KILLS_LEFT = 3, WIDTH = 5;
    private static final int SIZE = ROWS + PAIRS * WIDTH;

    private static int permissions(int guildId, obj_id player)
    {
        // This also works for actors on another game server. Never trust a permission sent by a UI.
        return guildId > 0 && isIdValid(player) && guildExists(guildId)
            ? guildGetMemberPermissions(guildId, player) : 0;
    }

    public static boolean isMember(int guildId, obj_id player)
    {
        return (permissions(guildId, player) & guild.GUILD_PERMISSION_MEMBER) != 0;
    }

    public static boolean canEdit(int guildId, obj_id player)
    {
        int required = guild.GUILD_PERMISSION_MEMBER | guild.GUILD_PERMISSION_RANK;
        return (permissions(guildId, player) & required) == required;
    }

    public static boolean request(obj_id player, int guildId, int pair, int action, int revision, int nonce) throws InterruptedException
    {
        obj_id master = getMasterGuildObject();
        if (!isIdValid(master) || !isIdValid(player) || !player.isAuthoritative() || !isPlayer(player) ||
            getGuildId(player) != guildId || !(action == VIEW ? isMember(guildId, player) : canEdit(guildId, player)))
            return false;
        dictionary params = new dictionary();
        params.put("player", player);
        params.put("guildId", guildId);
        params.put("pair", pair);
        params.put("action", action);
        params.put("revision", revision);
        params.put("nonce", nonce);
        return messageTo(master, "requestGuildSquadPvp", params, 0, false);
    }

    private static int[] read(obj_id master, int guildId)
    {
        String path = ROOT + "." + guildId;
        if (!hasObjVar(master, path))
            return new int[SIZE];
        int[] state = getIntArrayObjVar(master, path);
        if (state == null || state.length != SIZE || state[REVISION] < 0 ||
            state[ENABLED] < 0 || state[ENABLED] >= (1 << PAIRS))
            return null;
        for (int row = ROWS; row < SIZE; row += WIDTH)
        {
            int mode = state[row + MODE];
            if (mode != 0 && mode != SCORE && mode != KILLS)
                return null;
            for (int column = 1; column < WIDTH; ++column)
                if (state[row + column] < 0)
                    return null;
        }
        return state;
    }

    // Rank slots 75-78. Slot 57 is the unrelated practice squad.
    private static final String[] RANKS = {"gr_guild_squad_a", "gr_guild_squad_b", "gr_guild_squad_c", "gr_guild_squad_d"};

    public static int squadMask(int guildId, obj_id player)
    {
        if (!isMember(guildId, player))
            return 0;
        int mask = 0;
        for (int i = 0; i < RANKS.length; ++i)
            if (guildHasMemberRank(guildId, player, RANKS[i]))
                mask |= 1 << i;
        return mask;
    }

    public static int enabledPairs(int guildId)
    {
        obj_id master = getMasterGuildObject();
        if (guildId <= 0 || !isIdValid(master))
            return 0;
        int[] state = read(master, guildId);
        return state == null ? 0 : state[ENABLED];
    }

    // Retain only the newest master toggle while the member's local guild record catches up.
    static final String PENDING_SPACE_PAIRS = "guildPendingSpacePairs";

    public static int spacePairs(obj_id player, int guildId, dictionary change) throws InterruptedException
    {
        obj_id master = getMasterGuildObject();
        int[] state = isIdValid(master) ? read(master, guildId) : null;
        if (state == null)
            return 0;
        dictionary pending = utils.getDictionaryScriptVar(player, PENDING_SPACE_PAIRS);
        if (pending != null && (pending.getInt("squadGuildId") != guildId ||
            pending.getInt("squadRevision") <= state[REVISION]))
        {
            utils.removeScriptVar(player, PENDING_SPACE_PAIRS);
            pending = null;
        }
        if (change != null && change.getInt("squadGuildId") == guildId &&
            change.getInt("squadRevision") > (pending == null ? state[REVISION] : pending.getInt("squadRevision")) &&
            change.get("squadPairs") instanceof Integer && change.getInt("squadPairs") >= 0 &&
            change.getInt("squadPairs") < (1 << PAIRS))
        {
            pending = change;
            utils.setScriptVar(player, PENDING_SPACE_PAIRS, pending);
        }
        return pending == null ? state[ENABLED] : pending.getInt("squadPairs");
    }

    public static boolean hasNewerSettings(int guildId, int revision)
    {
        obj_id master = getMasterGuildObject();
        int[] state = isIdValid(master) ? read(master, guildId) : null;
        return state != null && state[REVISION] > revision;
    }

    public static boolean participates(int squads, int enabled)
    {
        int pair = 1;
        for (int left = 1; left < 8; left <<= 1)
            for (int right = left << 1; right <= 8; right <<= 1, pair <<= 1)
                if ((enabled & pair) != 0 && (squads & (left | right)) != 0)
                    return true;
        return false;
    }

    public static void onClone(obj_id player, int guildId) throws InterruptedException
    {
        int squads = squadMask(guildId, player);
        // The master toggle received for ship PvP applies to the same six ground pairings.
        // Use it at clone time even if the local guild record is still one update behind.
        if (squads != 0 && participates(squads, spacePairs(player, guildId, null)))
            setObjVar(player, "guild.squadReadyAt", getCalendarTime() + 60);
    }

    private static void snapshot(dictionary reply, int[] state)
    {
        int[] enabled = new int[PAIRS], mode = new int[PAIRS], left = new int[PAIRS], right = new int[PAIRS];
        for (int pair = 0; pair < PAIRS; ++pair)
        {
            int row = ROWS + pair * WIDTH;
            enabled[pair] = (state[ENABLED] >> pair) & 1;
            mode[pair] = state[row + MODE];
            if (mode[pair] != 0)
            {
                int column = mode[pair] == KILLS ? KILLS_LEFT : SCORE_LEFT;
                left[pair] = state[row + column];
                right[pair] = state[row + column + 1];
            }
        }
        reply.put("revision", state[REVISION]);
        reply.put("enabled", enabled);
        reply.put("mode", mode);
        reply.put("left", left);
        reply.put("right", right);
    }

    private static int apply(obj_id master, obj_id player, dictionary params, dictionary reply)
    {
        int guildId = params.getInt("guildId");
        if (!(params.get("action") instanceof Integer) || !(params.get("pair") instanceof Integer) ||
            !(params.get("revision") instanceof Integer))
            return INVALID;
        int action = params.getInt("action");
        int pair = params.getInt("pair");
        if (!(action == VIEW ? isMember(guildId, player) : canEdit(guildId, player)))
            return DENIED;
        if (action < VIEW || action > RESET || (action == VIEW ? pair != -1 : pair < 0 || pair >= PAIRS))
            return INVALID;
        int[] state = read(master, guildId);
        if (state == null)
            return INVALID;
        if (action != VIEW)
        {
            if (params.getInt("revision") != state[REVISION])
            {
                snapshot(reply, state);
                return STALE;
            }
            if (state[REVISION] == Integer.MAX_VALUE)
                return INVALID;
            int row = ROWS + pair * WIDTH;
            switch (action)
            {
                case ENABLE:
                    state[ENABLED] |= 1 << pair;
                    break;
                case DISABLE:
                    state[ENABLED] &= ~(1 << pair);
                    break;
                case SCORE:
                case KILLS:
                    state[row + MODE] = action;
                    break;
                case RESET:
                    for (int column = 1; column < WIDTH; ++column)
                        state[row + column] = 0;
                    break;
                default:
                    return INVALID;
            }
            ++state[REVISION];
            if (!setObjVar(master, ROOT + "." + guildId, state))
                return INVALID;
            // Tracking and reset writes also invalidate other members' open pages.
            // Only a pairing toggle changes combat eligibility.
            boolean toggle = action == ENABLE || action == DISABLE;
            obj_id[] members = guildGetMemberIdsWithPermissions(guildId, guild.GUILD_PERMISSION_MEMBER);
            if (members != null)
            {
                dictionary change = new dictionary();
                change.put("squadGuildId", guildId);
                change.put("squadRevision", state[REVISION]);
                if (toggle)
                    change.put("squadPairs", state[ENABLED]);
                for (obj_id member : members)
                {
                    if (toggle)
                        messageTo(member, "refreshSpaceGuildPvp", change, 1, false);
                    else if (member != player) // The editor receives the snapshot below.
                        messageTo(member, "refreshGuildSquadSettings", change, 1, false);
                }
            }
        }
        snapshot(reply, state);
        return OK;
    }

    public static void handle(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || !self.isAuthoritative() || self != getMasterGuildObject())
            return;
        obj_id player = params.getObjId("player");
        if (!isIdValid(player) || !(params.get("nonce") instanceof Integer))
            return;
        dictionary reply = new dictionary();
        reply.put("guildId", params.getInt("guildId"));
        reply.put("nonce", params.getInt("nonce"));
        reply.put("status", apply(self, player, params, reply));
        messageTo(player, "onGuildSquadPvpState", reply, 0, false);
    }

    public static void prune(obj_id self) throws InterruptedException
    {
        if (!self.isAuthoritative() || self != getMasterGuildObject())
            return;
        obj_var_list records = getObjVarList(self, ROOT);
        if (records != null)
            for (int i = records.getNumItems() - 1; i >= 0; --i)
            {
                String key = records.getObjVar(i).getName();
                if (!guildExists(utils.stringToInt(key)))
                    removeObjVar(self, ROOT + "." + key);
            }
    }
}

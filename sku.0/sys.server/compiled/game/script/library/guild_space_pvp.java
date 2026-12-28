package script.library;

import script.dictionary;
import script.obj_id;

/** Character state shared by the mixed and ship PvP checks. */
public final class guild_space_pvp extends script.base_script
{
    private static final String ROOT = "guild.space.";
    private static final String ID = ROOT + "id";
    private static final String WAR_READY = ROOT + "warReadyAt";
    private static final String SQUAD_READY = ROOT + "squadReadyAt";

    public static void refresh(obj_id player) throws InterruptedException
    {
        refresh(player, null);
    }

    public static void refresh(obj_id player, dictionary change) throws InterruptedException
    {
        if (!isIdValid(player) || !player.isAuthoritative() || !isPlayer(player))
            return;
        int id = getGuildId(player);
        // Withdraw the grant before replacing it. A partial record cannot authorize a fight.
        if (hasObjVar(player, ID))
            removeObjVar(player, ID);
        if (!guild_squad_pvp.isMember(id, player))
        {
            utils.removeScriptVar(player, guild_squad_pvp.PENDING_SPACE_PAIRS);
            return;
        }
        int squads = guild_squad_pvp.squadMask(id, player);
        int pairs = guild_squad_pvp.spacePairs(player, id, change);
        if ((hasObjVar(player, WAR_READY) || setObjVar(player, WAR_READY, 0)) &&
            (hasObjVar(player, SQUAD_READY) || setObjVar(player, SQUAD_READY, 0)) &&
            setObjVar(player, ROOT + "warEnabled", guild.isSpaceWarEnabled(id, player) ? 1 : 0) &&
            setObjVar(player, ROOT + "squads", squads) && setObjVar(player, ROOT + "pairs", pairs))
            setObjVar(player, ID, id);
    }

    public static void onRecovery(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !isPlayer(player) || getGuildId(player) <= 0)
            return;
        int ready = getCalendarTime() + 60;
        // Both space modes cool down on recovery. Do not alter ground flags or duel state.
        setObjVar(player, WAR_READY, ready);
        setObjVar(player, SQUAD_READY, ready);
        refresh(player);
    }

    public static void recordShipKill(obj_id attacker, obj_id defender) throws InterruptedException
    {
        if (attacker == defender || !space_utils.isPlayerControlledShip(attacker) ||
            !space_utils.isPlayerControlledShip(defender))
            return;
        obj_id killer = atmospheric_flight.getGuildPvpParticipant(attacker);
        obj_id victim = atmospheric_flight.getGuildPvpParticipant(defender);
        if (atmospheric_flight.isGuildWarOpponent(killer, victim))
            guildUpdateGuildWarKillTracking(killer, victim);
    }
}

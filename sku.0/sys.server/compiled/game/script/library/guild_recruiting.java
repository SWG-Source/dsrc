package script.library;

import script.dictionary;
import script.obj_id;
import script.obj_var_list;
import script.string_id;

public class guild_recruiting extends script.base_script
{
    private static final String PROFILES = "guildRecruiting";
    private static final String REQUEST_TIME = "guildRecruitingLastRequest";
    public static final String PAGES = "guildRecruitingPages.";
    private static final String TITLE = "@guild:menu_recruiting_info";
    private static final String[] TEXT = {"description", "playstyle", "website"};
    private static final String[] PROMPTS = {"prompt_desc_message", "prompt_playstyle_message", "prompt_website_message"};
    private static final String[] FLAGS = {"recruiting_new_members", "newbie_friendly", "no_rebel",
            "no_imperial", "no_neutral", "no_free_trial_account"};
    private static final String[] MINIMUMS = {"min_level", "min_character_age", "min_account_age", "min_badge_count",
            "min_lifetime_pvp_kill", "min_current_rebel_rank", "min_highest_rebel_rank",
            "min_current_imperial_rank", "min_highest_imperial_rank"};

    private static String profile(int id)
    {
        return PROFILES + "." + id + ".";
    }

    // Login times are available for offline characters through NameManager.
    // Snapshot once on the master, never when opening a page or on the guild update pulse.
    public static void snapshotActivity(obj_id master) throws InterruptedException
    {
        obj_var_list profiles = getObjVarList(master, PROFILES);
        if (profiles != null)
        {
            for (int i = profiles.getNumItems() - 1; i >= 0; --i)
            {
                String key = profiles.getObjVar(i).getName();
                if (!guildExists(utils.stringToInt(key)))
                    removeObjVar(master, PROFILES + "." + key);
            }
        }
        int now = getCalendarTime();
        for (int id : getAllGuildIds())
        {
            obj_id[] members = guildGetMemberIdsWithPermissions(id, guild.GUILD_PERMISSION_MEMBER);
            int regular = 0;
            int active = 0;
            if (members != null && members.length > 0)
            {
                for (obj_id member : members)
                {
                    int login = getPlayerLastLoginTime(member);
                    if (login > now - 30 * 86400)
                        ++regular;
                    if (login > now - 90 * 86400)
                        ++active;
                }
                regular = regular * 100 / members.length;
                active = active * 100 / members.length;
            }
            setObjVar(master, profile(id) + "activity", new int[]{regular, active});
        }
    }

    private static String faction(int hash)
    {
        if (hash == FACTION_HASH_REBEL)
            return "Rebel";
        if (hash == FACTION_HASH_IMPERIAL)
            return "Imperial";
        return "Neutral";
    }

    private static String wars(int id) throws InterruptedException
    {
        StringBuilder result = new StringBuilder();
        int[] enemies = guildGetEnemies(id);
        if (enemies != null)
        {
            for (int enemy : enemies)
            {
                if (guild.hasDeclaredWarAgainst(enemy, id))
                {
                    if (result.length() > 0)
                        result.append(", ");
                    result.append(guildGetName(enemy));
                }
            }
        }
        return result.length() > 0 ? result.toString() : "None";
    }

    private static String[] settings(obj_id master, int id) throws InterruptedException
    {
        String root = profile(id);
        String[] rows = new String[TEXT.length + FLAGS.length + MINIMUMS.length];
        int row = 0;
        for (String key : TEXT)
        {
            String value = getStringObjVar(master, root + key);
            rows[row++] = localize(new string_id("guild", key)) + ": " + (value == null ? "" : value) + "\\#.";
        }
        for (String key : FLAGS)
            rows[row++] = localize(new string_id("guild", key)) + ": " + (getIntObjVar(master, root + key) != 0 ? "Yes" : "No");
        for (String key : MINIMUMS)
            rows[row++] = localize(new string_id("guild", key)) + ": " + getIntObjVar(master, root + key);
        return rows;
    }

    public static void show(obj_id player, int id) throws InterruptedException
    {
        if (id <= 0 || !guildExists(id))
        {
            sendSystemMessageTestingOnly(player, "Use /guildRecruitingInfo followed by a guild name or abbreviation.");
            return;
        }
        obj_id master = getMasterGuildObject();
        int[] activity = getIntArrayObjVar(master, profile(id) + "activity");
        String title = guildGetName(id) + " [" + guildGetAbbrev(id) + "]";
        StringBuilder text = new StringBuilder(title);
        text.append("\nFaction: ").append(faction(guildGetCurrentFaction(id)));
        text.append("\nMembers: ").append(guildGetCountMembersOnly(id));
        text.append("\nRegular (30 days): ").append(activity == null ? 0 : activity[0]).append("%");
        text.append("\nActive (90 days): ").append(activity == null ? 0 : activity[1]).append("%");
        text.append("\nAt war with: ").append(wars(id));
        for (String row : settings(master, id))
            text.append("\n").append(row);

        boolean recruiting = getIntObjVar(master, profile(id) + "recruiting_new_members") != 0;
        int page = createSUIPage(sui.SUI_MSGBOX, player, player, "onRecruitingDetails");
        if (page < 0)
            return;
        setSUIProperty(page, "", sui.PROP_SIZE, "480,420");
        setSUIProperty(page, sui.MSGBOX_TITLE, sui.PROP_TEXT, title);
        setSUIProperty(page, sui.MSGBOX_PROMPT, sui.PROP_TEXT, text.toString());
        sui.msgboxButtonSetup(page, recruiting ? sui.OK_CANCEL : sui.OK_ONLY);
        if (recruiting)
            setSUIProperty(page, sui.MSGBOX_BTN_OK, sui.PROP_TEXT, "Request Membership");
        // The client returns the page ID even when several copies of this template are open.
        if (recruiting)
            utils.setScriptVar(player, PAGES + "request." + page, id);
        showSUIPage(page);
    }

    public static void respond(obj_id player, dictionary params) throws InterruptedException
    {
        String key = PAGES + "request." + params.getInt("pageId");
        if (!utils.hasScriptVar(player, key))
            return;
        int id = utils.getIntScriptVar(player, key);
        utils.removeScriptVar(player, key);
        if (id > 0 && sui.getIntButtonPressed(params) == sui.BP_OK && guildExists(id))
            requestMembership(player, id);
    }

    public static void edit(obj_id player, int id) throws InterruptedException
    {
        if (id <= 0 || !guildExists(id) || player != guildGetLeader(id))
            return;
        String prompt = "Select a field to edit its value or toggle Yes and No.";
        int page = sui.listbox(player, player, prompt, sui.OK_CANCEL, TITLE,
                settings(getMasterGuildObject(), id), "onRecruitingSetting");
        if (page >= 0)
            utils.setScriptVar(player, PAGES + "edit." + page, id);
    }

    public static void selectSetting(obj_id player, dictionary params) throws InterruptedException
    {
        String key = PAGES + "edit." + params.getInt("pageId");
        int id = utils.getIntScriptVar(player, key);
        utils.removeScriptVar(player, key);
        if (id <= 0 || !guildExists(id) || player != guildGetLeader(id) || sui.getIntButtonPressed(params) != sui.BP_OK)
            return;
        int row = sui.getListboxSelectedRow(params);
        if (row < 0 || row >= TEXT.length + FLAGS.length + MINIMUMS.length)
            return;
        if (row >= TEXT.length && row < TEXT.length + FLAGS.length)
        {
            submit(player, id, row, "");
            return;
        }
        boolean text = row < TEXT.length;
        String field = text ? TEXT[row] : MINIMUMS[row - TEXT.length - FLAGS.length];
        String path = profile(id) + field;
        obj_id master = getMasterGuildObject();
        String current = text ? getStringObjVar(master, path) : Integer.toString(getIntObjVar(master, path));
        dictionary options = new dictionary();
        options.put(sui.INPUTBOX_INPUT + "-Text", current == null ? "" : current);
        String prompt = text ? "@guild:" + PROMPTS[row] : "Enter a non-negative whole number. Use 0 for no minimum.";
        int page = sui.inputbox(player, player, prompt, sui.OK_CANCEL, "@guild:" + field,
                sui.INPUT_NORMAL, null, "onRecruitingValue", options);
        if (page >= 0)
            utils.setScriptVar(player, PAGES + "input." + page, new int[]{id, row});
    }

    public static void enterValue(obj_id player, dictionary params) throws InterruptedException
    {
        String key = PAGES + "input." + params.getInt("pageId");
        int[] context = utils.getIntArrayScriptVar(player, key);
        utils.removeScriptVar(player, key);
        if (context == null || sui.getIntButtonPressed(params) != sui.BP_OK)
            return;
        String value = sui.getInputBoxText(params);
        if (value != null && value.length() <= sui.MAX_INPUT_LENGTH)
            submit(player, context[0], context[1], value.trim());
    }

    private static void submit(obj_id player, int id, int row, String value) throws InterruptedException
    {
        dictionary change = new dictionary();
        change.put("player", player);
        change.put("id", id);
        change.put("row", row);
        change.put("value", value);
        messageTo(getMasterGuildObject(), "updateGuildRecruiting", change, 0, false);
    }

    // Only the authoritative master writes a setting. Never accept a path or guild from the client.
    public static void update(obj_id master, dictionary change) throws InterruptedException
    {
        int id = change.getInt("id");
        obj_id player = change.getObjId("player");
        if (!guildExists(id) || player != guildGetLeader(id))
            return;
        String root = profile(id);
        int row = change.getInt("row");
        String value = change.getString("value");
        if (row < TEXT.length)
            setObjVar(master, root + TEXT[row], value.replaceAll("\\p{Cntrl}", " "));
        else if (row < TEXT.length + FLAGS.length)
        {
            String path = root + FLAGS[row - TEXT.length];
            setObjVar(master, path, getIntObjVar(master, path) == 0 ? 1 : 0);
        }
        else
        {
            try
            {
                int number = Integer.parseInt(value);
                if (number < 0)
                    throw new NumberFormatException();
                setObjVar(master, root + MINIMUMS[row - TEXT.length - FLAGS.length], number);
            }
            catch (NumberFormatException invalid)
            {
                change.put("invalid", true);
            }
        }
        messageTo(player, "refreshGuildRecruiting", change, 0, false);
    }

    private static void requestMembership(obj_id player, int id) throws InterruptedException
    {
        obj_id master = getMasterGuildObject();
        String root = profile(id);
        if (getIntObjVar(master, root + "recruiting_new_members") == 0)
            return;
        int now = getCalendarTime();
        if (now - getIntObjVar(player, REQUEST_TIME) < 15 * 60)
        {
            sendSystemMessageTestingOnly(player, "Please wait 15 minutes between guild membership requests.");
            return;
        }
        int alignment = pvpGetAlignedFaction(player);
        String excluded = alignment == FACTION_HASH_REBEL ? "no_rebel" :
                alignment == FACTION_HASH_IMPERIAL ? "no_imperial" : "no_neutral";
        int level = getLevel(player);
        int birth = getPlayerBirthDate(player);
        int age = birth < 0 ? 0 : getCurrentBirthDate() - birth;
        String[] badges = getCompletedCollectionSlotsInBook(player, badge.BADGE_BOOK);
        int count = badges == null ? 0 : badges.length;
        dictionary account = getAccountTimeData(player);
        // Match the account-age title's day count. A missing entitlement cannot prove a positive minimum.
        int minimumDays = getIntObjVar(master, root + "min_account_age");
        if (minimumDays > 0 && account == null)
        {
            sendSystemMessageTestingOnly(player, "Account age is unavailable. Your membership request was not sent.");
            return;
        }
        int days = account == null ? 0 : account.getInt("total_entitled_time");
        int kills = pvpGetLifetimePvpKills(player);
        int currentRank = pvpGetCurrentGcwRank(player);
        int rebelRank = pvpGetMaxGcwRebelRank(player);
        int imperialRank = pvpGetMaxGcwImperialRank(player);
        // Rank minimums bind only a requester of the same faction. A neutral requester has none to meet.
        boolean rankTooLow = false;
        if (alignment == FACTION_HASH_REBEL)
            rankTooLow = currentRank < getIntObjVar(master, root + "min_current_rebel_rank") ||
                    rebelRank < getIntObjVar(master, root + "min_highest_rebel_rank");
        else if (alignment == FACTION_HASH_IMPERIAL)
            rankTooLow = currentRank < getIntObjVar(master, root + "min_current_imperial_rank") ||
                    imperialRank < getIntObjVar(master, root + "min_highest_imperial_rank");
        if (getIntObjVar(master, root + excluded) != 0 ||
                (getIntObjVar(master, root + "no_free_trial_account") != 0 && isFreeTrialAccount(player)) ||
                level < getIntObjVar(master, root + "min_level") ||
                age < getIntObjVar(master, root + "min_character_age") ||
                days < minimumDays ||
                count < getIntObjVar(master, root + "min_badge_count") ||
                kills < getIntObjVar(master, root + "min_lifetime_pvp_kill") || rankTooLow)
        {
            sendSystemMessageTestingOnly(player, "You do not meet the guild's recruiting requirements.");
            return;
        }
        String body = getName(player) + " requests membership in " + guildGetName(id) + ".\nFaction: " +
                faction(alignment) + "\nLevel: " + level + "\nBadges: " + count +
                "\nLifetime PvP Kills: " + kills + "\nCurrent GCW Rank: " + currentRank +
                "\nHighest GCW Rebel Rank: " + rebelRank + "\nHighest GCW Imperial Rank: " + imperialRank;
        obj_id leader = guildGetLeader(id);
        boolean sent = sendRequest(id, leader, body);
        obj_id[] sponsors = guildGetMemberIdsWithPermissions(id, guild.GUILD_PERMISSION_SPONSOR);
        if (sponsors != null)
        {
            for (obj_id member : sponsors)
                if (member != leader)
                    sent |= sendRequest(id, member, body);
        }
        if (!sent)
        {
            sendSystemMessageTestingOnly(player, "No guild recipients were available. Your membership request was not sent.");
            return;
        }
        setObjVar(player, REQUEST_TIME, now);
        sendSystemMessageTestingOnly(player, "Guild Membership Request sent.");
    }

    private static boolean sendRequest(int id, obj_id recipient, String body) throws InterruptedException
    {
        if (!isIdValid(recipient))
            return false;
        String name = guildGetMemberName(id, recipient);
        if (name == null || name.isEmpty())
            return false;
        chatSendPersistentMessage("system", name, "Guild Membership Request", body, null);
        return true;
    }
}

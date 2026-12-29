package script.library;

import script.dictionary;
import script.location;
import script.obj_id;

import java.util.Arrays;
import java.util.List;

public class fishing extends script.base_script {

    public fishing()
    {
    }

    /*
    Config options for customizing fishing system via localOptions.cfg (values represent defaults)

    [Fishing]
    elusiveFishEnabled=true
    elusiveFishChance=0.5
    elusiveFishMaxPerGalaxy=70
    elusiveFishOverrideOneTypePerGalaxyLimit=false
    elusiveFishShowDuplicatesOnLeaderboard=false
     */

    public static final int ELUSIVE_FISH_MAX_GALAXY = 70;
    public static final double ELUSIVE_FISH_CHANCE = 0.005d; // Raw fallback probability (0.5%)
    static final int ELUSIVE_PROGRESS_CAP = 500;
    public static final String ELUSIVE_FISH_TABLE = "datatables/fishing/fish/elusive_fish.iff";
    public static final String OBJVAR_ELUSIVE_FISH_PLAYER_CAUGHT_COUNT = "fishing.elusive_fish_caught"; // count also used for guild/city travel point perk
    public static final String OBJVAR_ELUSIVE_FISH_LEADERBOARD_COUNT_TOTAL = "elusive_fish.leaderboard_total";
    public static final String OBJVAR_ELUSIVE_FISH_LEADERBOARD_TREE = "elusive_fish.leaderboard.e_";
    public static final String OBJVAR_ELUSIVE_FISH_LEADERBOARD_HOLDER = "elusive_fish.leaderboard_holder.e_";
    public static final String SCRIPTVAR_ELUSIVE_CAUGHT = "elusive_fish.caught.e_";
    public static final String OBJVAR_ELUSIVE_FISH_COUNT_TABLE_TREE = "elusive_fish.count_table.fish_";
    public static final String OBJVAR_ELUSIVE_FISH_COUNT_TABLE_MADE = "elusive_fish.count_table_made";
    public static final String OBJVAR_ELUSIVE_FISH_COUNT_TOTAL= "elusive_fish.count_rewarded_total";
    public static final String OBJVAR_PLANET_OBJECT_REFERENCE = "master_fishing_object";
    public static final String OBJVAR_LARGEST_FISH_CAUGHT_THIS_PERIOD = "fishing.record_fish_current_max";

    /**
     * getMasterFishingObject
     * The Master Fishing Object is an invisible ghost object which exists in the world to store information about fishing records and data (as ObjVars).
     * A controller in tatooine_5_5 buildout uses fishing.controller script to handle MFO creation.
     * The controller spawns the master object if it doesn't exist OnInitialize, attaches fishing.master_object, and persists to the world
     * @return The obj_id of the master fishing object
     */
    public static obj_id getMasterFishingObject() throws InterruptedException {
        return getObjIdObjVar(getPlanetByName("tatooine"), OBJVAR_PLANET_OBJECT_REFERENCE);
    }

    /**
     * isFish
     * Validates by template if the object specified is a fish GOT
     * @param fish the fish to check
     * @return true if the object is a fish
     */
    public static boolean isFish(obj_id fish) throws InterruptedException {
        String template = getTemplateName(fish);
        return template.contains("fishing/fish/") && !template.contains("tank");
    }

    /**
     * getFishSpecies
     * Parses the raw fish species/type (e.g. "Blackfish") from the stored name that includes other information
     * Works on basic, non-rare fish only
     * @param fish the fish to get the species of
     * @return the species of the fish
     */
    public static String getFishSpecies(obj_id fish) throws InterruptedException {
        String name = getStringObjVar(fish, "fish.name");
        return name.substring(0, name.indexOf("_"));
    }

    //TODO getFishSpecies and getFishPlanet need handling for parsing for "rare" fish

    /**
     * getFishPlanet
     * Parses the raw origin planet of the fish (the planet the fish was caught on)
     * Works on basic, non-rare fish only
     * @param fish the fish to get the origin planet of
     * @return the origin planet of the fish
     */
    public static String getFishPlanet(obj_id fish) throws InterruptedException {
        String name = getStringObjVar(fish, "fish.name");
        return name.substring(name.indexOf("_") + 1);
    }

    /**
     * getFishLength
     * @param fish the fish to get the length of
     * @return the length of the fish
     */
    public static float getFishLength(obj_id fish) throws InterruptedException {
        return getFloatObjVar(fish, "fish.length");
    }

    /**
     * getFishCaughtLocation
     * @param fish the fish
     * @return the location object of where it was caught
     */
    public static location getFishCaughtLocation(obj_id fish) throws InterruptedException {
        return getLocationObjVar(fish, "fish.location");
    }

    /**
     * getFishCaughtTime
     * @param fish the fish
     * @return the unix timestamp of when it was caught
     */
    public static int getFishCaughtTime(obj_id fish) throws InterruptedException {
        return getIntObjVar(fish, "fish.time");
    }

    /**
     * getFishCaughtTimeReadable
     * @param fish the fish
     * @return the caught time of the fish in a readable GMT format
     */
    public static String getFishCaughtTimeReadable(obj_id fish) throws InterruptedException {
        return getCalendarTimeStringGMT(getFishCaughtTime(fish));
    }

    /**
     * getFishCatcher
     * @param fish the fish
     * @return the name of the player who caught the fish
     */
    public static String getFishCatcher(obj_id fish) throws InterruptedException {
        return getStringObjVar(fish, "fish.catcher");
    }

    /**
     * getFishCatcherObjectId
     * @param fish the fish
     * @return the ObjID of the player who caught the fish
     */
    public static obj_id getFishCatcherObjectId(obj_id fish) throws InterruptedException {
        return getPlayerIdFromFirstName(getFishCatcher((fish)));
    }


    // ***********************************************
    // ** Elusive Fish Stuff
    // ***********************************************
    // Elusive Fish are non-collection fish divided per planet (10 base planets)
    // Striped, Ray, Laa, Faa, Bluefish, Blowfish, and Blackfish (7*10 = 70 total)
    // Limited to 1 caught of each type per galaxy

    /**
     * isElusiveFish
     * @param fish the fish to check
     * @return true if the fish is elusive
     */
    public static boolean isElusiveFish(obj_id fish) throws InterruptedException {
        return hasScript(fish, "fishing.elusive_fish");
    }

    /**
     * isElusiveFishTypeEligible
     * @param fish the fish to check
     * @return true if the fish is of an allowed type that can become elusive (from ELUSIVE_FISH_TABLE).
     */
    public static boolean isElusiveFishTypeEligible(obj_id fish) throws InterruptedException {
        List<String> fishTable = Arrays.asList(dataTableGetStringColumn(ELUSIVE_FISH_TABLE, "fish"));
        String fishType = getStringObjVar(fish, "fish.name");
        return fishTable.contains(fishType);
    }

    // GU19.17 counts prior real catches across the galaxy. GU19.23 raises that same chance.
    static double elusiveChance(double base, int priorCatches) {
        double progress = (double) Math.min(priorCatches, ELUSIVE_PROGRESS_CAP) / ELUSIVE_PROGRESS_CAP;
        return Math.min(1.0d, base * (1.0d + progress) * 1.25d);
    }

    public static boolean rollElusive(int priorCatches) throws InterruptedException {
        if (!utils.checkConfigFlag("Fishing", "elusiveFishEnabled")) {
            return false;
        }
        String cfgChance = getConfigSetting("Fishing", "elusiveFishChance");
        double base = cfgChance == null ? ELUSIVE_FISH_CHANCE : Double.parseDouble(cfgChance) / 100.0d;
        return Math.random() < elusiveChance(base, priorCatches);
    }

    // Only the persistent master may reserve a catch. Do this before either reward message.
    public static boolean claimElusive(obj_id master, String pair, obj_id fish, String name, obj_id player,
                                    String length, String place, String time) throws InterruptedException {
        String countKey = OBJVAR_ELUSIVE_FISH_COUNT_TABLE_TREE + pair;
        int caught = getIntObjVar(master, countKey);
        int total = getIntObjVar(master, OBJVAR_ELUSIVE_FISH_COUNT_TOTAL);
        if (!utils.checkConfigFlag("Fishing", "elusiveFishOverrideOneTypePerGalaxyLimit")
                && (caught > 0 || total >= getMaxElusiveFishAllowedInGalaxy())) {
            return false;
        }
        if (caught == 0 || utils.checkConfigFlag("Fishing", "elusiveFishShowDuplicatesOnLeaderboard")) {
            int split = pair.indexOf('_');
            int caughtAt = Integer.parseInt(time);
            String[] entry = { pair.substring(0, split), pair.substring(split + 1), length + "m",
                    name, place, getCalendarTimeStringGMT(caughtAt) };
            int index = getIntObjVar(master, OBJVAR_ELUSIVE_FISH_LEADERBOARD_COUNT_TOTAL);
            setObjVar(master, countKey, caught + 1);
            setObjVar(master, OBJVAR_ELUSIVE_FISH_COUNT_TOTAL, total + 1);
            setObjVar(master, OBJVAR_ELUSIVE_FISH_LEADERBOARD_TREE + index, entry);
            setObjVar(master, OBJVAR_ELUSIVE_FISH_LEADERBOARD_HOLDER + index, player);
            setObjVar(master, OBJVAR_ELUSIVE_FISH_LEADERBOARD_COUNT_TOTAL, index + 1);
            // Only a pending weekly update needs the raw time. A restart samples every saved entry.
            utils.setScriptVar(master, SCRIPTVAR_ELUSIVE_CAUGHT + index, caughtAt);
        }
        dictionary award = new dictionary();
        award.put("pair", pair);
        award.put("fish", fish);
        messageTo(fish, "handleElusiveFish", award, 0, true);
        messageTo(player, "handleElusiveCredit", award, 0, true);
        return true;
    }

    // The angler behind a list entry. Entries written before the holder was stored keep only a
    // display name, which cannot identify a character safely, so they supply no travel point.
    public static obj_id getElusiveHolder(obj_id master, int index) throws InterruptedException {
        return getObjIdObjVar(master, OBJVAR_ELUSIVE_FISH_LEADERBOARD_HOLDER + index);
    }

    public static void creditElusive(obj_id player, String pair, obj_id fish) throws InterruptedException {
        if (!badge.hasBadge(player, "bdg_fishing_elusive_fish_" + pair)) {
            badge.grantBadge(player, "bdg_fishing_elusive_fish_" + pair);
        }
        setObjVar(player, OBJVAR_ELUSIVE_FISH_PLAYER_CAUGHT_COUNT,
                getIntObjVar(player, OBJVAR_ELUSIVE_FISH_PLAYER_CAUGHT_COUNT) + 1);
        CustomerServiceLog("elusive_fish", getPlayerName(player) + " (" + player + ") caught elusive fish " + pair + " (" + fish + ")");
    }

    /**
     * getMaxElusiveFishAllowedInGalaxy
     * @return the max number of elusive fish that can be found in the galaxy (70 is SOE default, or use config to override)
     */
    public static int getMaxElusiveFishAllowedInGalaxy() throws InterruptedException {
        int configMaxElusiveFish = utils.getIntConfigSetting("Fishing", "elusiveFishMaxPerGalaxy");
        if (configMaxElusiveFish > 0) {
            return configMaxElusiveFish;
        } else {
            return ELUSIVE_FISH_MAX_GALAXY;
        }
    }

    public static void showElusiveFishLeaderboard(obj_id player, dictionary data) throws InterruptedException {
        int fishCount = data.getInt("count");
        if (fishCount == 0) {
            sendSystemMessageTestingOnly(player, "No ELUSIVE Fish have been captured yet so the Leaderboard is empty.");
            return;
        }
        String prompt = "Showing all caught ELUSIVE Fish on the " + getClusterName() + " Galaxy as of " + getCalendarTimeStringGMT(getCalendarTime());
        String[] columns = { "Type", "Planet", "Length", "Angler", "Location", "Time Caught" };
        String[] columnTypes = { "text", "text", "text", "text", "text", "text" };
        String[][] leaderboardData = new String[fishCount][];
        for (int i = 0; i < fishCount; i++) {
            leaderboardData[i] = data.getStringArray("entry" + i);
        }
        sui.table(player, player, sui.OK_ONLY, "ELUSIVE Fish Leaderboard", "noHandler", prompt, columns, columnTypes, leaderboardData, true, true);
    }

    /**
     * Determines if you are eligible to contribute to your city's fishing score in the current period
     * Based on the requirement that: You must have a declared residence in the city, and you must not have moved during the current period
     */
    public static boolean isCityMemberEligibleToContributeToCityFishingScore(obj_id player) throws InterruptedException {
        return (getCitizenOfCityId(player) > 0) && (getIntObjVar(player, player_structure.VAR_RESIDENCE_CAN_DECLARE) > (getGameTime() + 25200));
    }

    /**
     * Determines if you are eligible to contribute to your guild's fishing score in the current period
     * Based on the requirement that you must be a member of a guild and held that membership for longer than the current period
     */
    public static boolean isGuildMemberEligibleToContributeToGuildFishingScore(obj_id player) throws InterruptedException {
        return (getGuildId(player) > 0) && (getIntObjVar(player, guild.VAR_TIME_JOINED_CURRENT_GUILD) > (getGameTime() + 25200));
    }

}

package perso.project.xbox360;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.apache.commons.io.FilenameUtils;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import perso.project.model.AchievementData;
import perso.project.model.GameData;
import perso.project.model.Model;
import perso.project.model.enums.ConsoleSourceEnum;
import perso.project.standalone.AbstractHTMLStandaloneRequestService;
import perso.project.utils.GenericUtils;

@ApplicationScoped
public class Xbox360RequestService extends AbstractHTMLStandaloneRequestService {
	static final String PROFILE_INFO_ID = "00010000";
	static final String EXTENSION = "gpd";
	static final String XDBF_MAGIC = "58444246";
	static final String ACHIEVEMENT_MAGIC = "0000001C";
	static final int ENTRY_SIZE = 36;
	static final int FREE_ENTRY_SIZE = 16;
	static final String NULL_SEPARATION = "0000";
	static final int UNLOCKED_FLAG = 0x20000;

	int currentIndex = 0;

	@Inject
	@ConfigProperty(name = "xbox360.emulator.data")
	private Path xboxEmulatorData;

	@Inject
	@ConfigProperty(name = "xbox360.html.folder.path")
	private Path xbox360HTMLPath;

	@Inject
	@ConfigProperty(name = "xbox360.local.data.path")
	private Path xbox360LocalDataPath;

	@Override
	protected Path getHTMLPath() {
		return xbox360HTMLPath;
	}

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.XBOX_360;
	}

	@Override
	protected int getId() {
		return Model.XBOX360_CONSOLE_ID;
	}

	@Override
	protected Path getLocalDataPath() {
		return xbox360LocalDataPath;
	}

	@Override
	protected void parseDocument(final File htmlFile, final List<GameData> gameData, Document document) {
		final Element gameList = document.select("section.section").selectFirst("ul.list");
		final Elements gameLis = gameList.select("li");

		for (final Element gameLi : gameLis) {
			final GameData data = new GameData();
			data.setConsoleId(getId());
			data.setConsoleName(getSource().getName());
			parseGameDataFromLI(data, gameLi);
			// Add region to JP games
			if (htmlFile.getName().startsWith("JP")) {
				data.setTitle(data.getTitle() + " (JP)");
			}
			// Ignore duplicates for Xbox, no way to differentiate
			if (gameData.stream()
					.anyMatch(existing -> existing.getTitle().toLowerCase().equals(data.getTitle().toLowerCase()))) {
				Log.warn("Game " + data.getTitle() + " (" + data.getId() + ") is duplicate for " + getSource().getName()
						+ ". Ignoring.");
				continue;
			}
			gameData.add(data);
			model.getConsoleDataMap().get(getId()).getGameDataMap().put(data.getId(), data);
		}
	}

	private GameData parseGameDataFromLI(final GameData data, final Element gameTr) {
		// Title
		final Element gameText = gameTr.selectFirst("h4.h-5");
		data.setTitle(gameText.text());

		// Id
		data.setId(id++);

		// Trophies total
		final Element trophyCount = gameTr.selectFirst("div.achievements");
		final String[] splitStr = trophyCount.text().split(" / ");
		final int total = Integer.parseInt(splitStr[0]);
		data.setTotalAchievements(total);

		// Points
		final int points = Integer.parseInt(splitStr[1]);
		data.setTotalPoints(points);
		// Fake ratio because unknown
		computeRatioFromTrophies(data);

		Log.debug("Getting " + getSource() + " game " + data.getTitle() + " (" + data.getId() + ") with "
				+ data.getTotalAchievements() + " trophies");
		return data;
	}

	/**
	 * Computes achievement points and unlock percentage based on trophies number
	 * and total points
	 * 
	 * @param ach
	 * @param rarity
	 */
	protected void computePointsFromAchievementData(final GameData gameData, final AchievementData ach) {
		// Set points
		ach.setPoints(gameData.getTotalPoints() / gameData.getTotalAchievements());
		setUnlockPercentage(ach);

		computeRealPointsForAchievement(ach);
	}

	/**
	 * Compute game ratio based on trophies number and points number
	 * 
	 * @param gameData
	 */
	private void computeRatioFromTrophies(final GameData gameData) {
		int achId = 1;
		for (int i = 0; i < gameData.getTotalAchievements(); i++) {
			final AchievementData dummyAch = new AchievementData();
			dummyAch.setId(achId++);
			computePointsFromAchievementData(gameData, dummyAch);
			gameData.getAchievementData().add(dummyAch);
		}

		gameData.setTruePoints(gameData.getAchievementData().stream().mapToInt(AchievementData::getRealPoints).sum());
		gameData.setRatio((double) gameData.getTruePoints() / gameData.getTotalPoints());
	}

	@Override
	protected void parseAchievementsFiles() {
		readStandaloneGamesByIds();
		// Find folder for profile info
		File profileInfoFolder = null;
		String profileId = "";
		try {
			final Optional<Path> profileInfoFolderOpt = Files.find(xboxEmulatorData, 50, (p, bfa) -> bfa.isDirectory())
					.filter(f -> f.endsWith(PROFILE_INFO_ID)).findFirst();
			if (profileInfoFolderOpt.isPresent()) {
				profileInfoFolder = profileInfoFolderOpt.get().toFile().listFiles()[0];
				profileId = profileInfoFolder.getParent();
			}
		} catch (IOException e) {
			Log.error("Could not find Xenia profile", e);
		}
		if (profileInfoFolder == null || profileId.isEmpty()) {
			Log.error("Could not find Xenia profile");
			return;
		}

		for (final File gameDataFile : profileInfoFolder.listFiles()) {
			// Do not parse non GPD files
			if (!FilenameUtils.getExtension(gameDataFile.getName()).equals(EXTENSION)
					// Ignore profile file
					|| FilenameUtils.removeExtension(gameDataFile.getName()).equals(profileId)) {
				continue;
			}

			final String gameUUID = FilenameUtils.removeExtension(gameDataFile.getName());
			final String gameName = model.getStandaloneGamesByIds().get(getSource()).get(gameUUID);
			if (gameName == null) {
				Log.error("No Xbox360 game found for UUID " + gameUUID);
				continue;
			}
			final Optional<GameData> gameDataOpt = model.getConsoleDataMap().get(Model.XBOX360_CONSOLE_ID)
					.getGameDataMap().values().stream().filter(g -> g.getTitle().equals(gameName)).findFirst();
			if (gameDataOpt.isEmpty()) {
				Log.error("No Xbox360 game found for name " + gameName + " and UUID " + gameUUID);
				continue;
			}
			// Link game to UUID
			gameDataOpt.get().setUUID(gameUUID);

			readAchievementsFile(gameDataOpt.get(), gameDataFile);
			parseAchievementData(gameDataOpt.get());
		}
	}

	private GameData readAchievementsFile(final GameData gameData, final File gameDataFile) {
		String hexStr = "";
		try (final FileInputStream fis = new FileInputStream(gameDataFile)) {
			final byte[] bytes = fis.readAllBytes();
			for (final byte b : bytes) {
				hexStr += String.format("%02x", b).toUpperCase();
			}
		} catch (final IOException e) {
			Log.error("Could not read " + gameDataFile);
		}
		currentIndex = 0;
		// Read XdbfHeader struct from Xenia in xdbf_io.h
		final String magic = readBytes(hexStr, 8);
		if (!XDBF_MAGIC.equals(magic)) {
			Log.error("Incorrect XDBF magic " + magic);
			return gameData;
		}
		// Version, unused
		readBytes(hexStr, 8);
		final int entryCount = Integer.parseInt(readBytes(hexStr, 8), 16);
		// Entry used, unused. We only use total entry count
		readBytes(hexStr, 8);
		final int freeCount = Integer.parseInt(readBytes(hexStr, 8), 16);
		// Free used, unused. We only use total free count
		readBytes(hexStr, 8);

		// Now, since we have the number of entries in first part of DBF file, we can
		// skip ahead to achievement data
		readBytes(hexStr, entryCount * ENTRY_SIZE);
		readBytes(hexStr, freeCount * FREE_ENTRY_SIZE);

		final String achievementsHexStr = hexStr.substring(currentIndex);
		currentIndex = 0;
		// We now are at the start of the achievement data
		readAchievementsDataFromFile(gameData, achievementsHexStr);

		return gameData;
	}

	private GameData readAchievementsDataFromFile(final GameData gameData, final String hexStr) {
		gameData.getAchievementData().clear();
		String achievementMagic = readBytes(hexStr, 8);
		while (ACHIEVEMENT_MAGIC.equals(achievementMagic)) {
			final AchievementData ach = new AchievementData();
			final int achievementId = Integer.parseInt(readBytes(hexStr, 8), 16);
			// Image id, unused because images are in game file, not emulator
			readBytes(hexStr, 8);
			final int points = Integer.parseInt(readBytes(hexStr, 8), 16);
			final int flags = Integer.parseInt(readBytes(hexStr, 8), 16);
			// Unlock time, unused
			readBytes(hexStr, 16);
			final String title = readUntilNull(hexStr);
			final String unlockedDescription = readUntilNull(hexStr);
			// Description, unused (use unlocked description instead for hidden
			// achievements)
			readUntilNull(hexStr);

			ach.setId(achievementId);
			ach.setDisplayOrder(ach.getId());
			ach.setAchieved((flags & UNLOCKED_FLAG) == UNLOCKED_FLAG);
			ach.setPoints(points);
			setUnlockPercentage(ach);

			computeRealPointsForAchievement(ach);
			ach.setDisplayName(GenericUtils.hexToAscii(title));
			ach.setDescription(GenericUtils.hexToAscii(unlockedDescription));

			gameData.getAchievementData().add(ach);

			achievementMagic = readBytes(hexStr, 8);
		}

		return gameData;
	}

	public GameData getFullGameData(final int gameId) {
		Log.info("Getting full game data for Xbox 360 game " + gameId);
		final GameData existingGameData = model.getConsoleDataMap().get(Model.XBOX360_CONSOLE_ID).getGameDataMap()
				.get(gameId);
		if (existingGameData == null) {
			Log.error("No Xbox 360 game found for id " + gameId);
			return null;
		}

		// First, re-read local files
		getLocalData();

		parseAchievementsFiles();
		// Images for Xenia games are located within the game itself, so we can't get
		// images
		parseImages(existingGameData);
		return existingGameData;
	}

	private GameData parseImages(final GameData gameData) {
		gameData.setImageURL(Model.DEFAULT_GAME_IMAGE);
		gameData.getAchievementData().forEach(ach -> {
			ach.setIconLockedURL(Model.DEFAULT_LOCKED_ICON);
			ach.setIconUnlockedURL(Model.DEFAULT_UNLOCKED_ICON);
		});

		return gameData;
	}

	private String readBytes(final String str, final int nbr) {
		final String sub = str.substring(currentIndex, currentIndex + nbr);
		currentIndex += nbr;
		return sub;
	}

	private String readUntilNull(final String string) {
		// String read is in format 004800560057
		// We read 4 bytes to check for null separato but ignore the 00 ones
		String totalRead = "";
		String byteRead = readBytes(string, 4);
		while (!NULL_SEPARATION.equals(byteRead)) {
			totalRead += byteRead.substring(2);
			byteRead = readBytes(string, 4);
		}
		return totalRead;
	}

	/**
	 * Sets unlock percentage based on points number
	 * 
	 * @param ach
	 * @return Updated achievement data
	 */
	private AchievementData setUnlockPercentage(final AchievementData ach) {
		if (ach.getPoints() <= 10) {
			ach.setUnlockPercentage(50);
		} else if (10 < ach.getPoints() && ach.getPoints() <= 30) {
			ach.setUnlockPercentage(20);
		} else if (30 < ach.getPoints() && ach.getPoints() <= 50) {
			ach.setUnlockPercentage(10);
		} else if (50 < ach.getPoints() && ach.getPoints() <= 100) {
			ach.setUnlockPercentage(5);
		} else {
			ach.setUnlockPercentage(1);
		}

		return ach;
	}
}

package perso.project.standalone;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpResponse;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;

import io.quarkus.logging.Log;
import perso.project.model.AchievementData;
import perso.project.model.ConsoleData;
import perso.project.model.GameData;
import perso.project.model.enums.AchievementRarityEnum;
import perso.project.utils.SleepUtils;

/**
 * Class with common methods for PSN games (PS3, PSVita, PS4) using PSRay API
 */
public abstract class AbstractPSNRequestService extends AbstractStandaloneRequestService {
	static final String MAIN_URI = "https://api.psray.net/";

	static final String TROPHIES_METHOD = "trophies";

	static final int DELAY_MS = 5000;
	static final String PSN_UUID_FORMAT = "{0} ({1})";

	protected static final int BRONZE_POINTS = 15;
	protected static final int SILVER_POINTS = 30;
	protected static final int GOLD_POINTS = 90;
	protected static final int PLATINUM_POINTS = 300;

	protected static final int BRONZE_UNLOCK_PERCENTAGE = 50;
	protected static final int SILVER_UNLOCK_PERCENTAGE = 20;
	protected static final int GOLD_UNLOCK_PERCENTAGE = 10;
	protected static final int PLATINUM_UNLOCK_PERCENTAGE = 5;

	protected abstract String getPlatformFilter();

	/**
	 * Creates <b>blocking</b> HTTP request
	 * 
	 * @param method
	 * @param params
	 * @return
	 */
	HttpResponse<String> requestData(final String method, final String... params) {
		try {
			final StringBuilder uriString = new StringBuilder();
			uriString.append(MAIN_URI).append(method).append("/").append("?");
			for (final String param : params) {
				uriString.append("&").append(param);
			}
			final URI uri = new URI(uriString.toString());
			return requestHttpURI(uri);
		} catch (final URISyntaxException e) {
			Log.error("Error creating URI", e);
			return null;
		}
	}

	/**
	 * Gets list of games for current source
	 */
	@Override
	protected List<GameData> getGamesData() {
		Log.info("Getting games data for " + getSource());
		final List<GameData> gameData = new ArrayList<>();
		// Pagination
		requestGamesDataLoop(1, gameData);

		// If game name already exists, add UUID
		gameData.forEach(g -> {
			final List<GameData> gamesWithSameName = gameData.stream()
					.filter(existingGame -> g.getTitle().equals(existingGame.getTitle())).toList();
			if (gamesWithSameName.size() > 1) {
				gamesWithSameName.forEach(game -> {
					game.setTitle(MessageFormat.format(PSN_UUID_FORMAT, game.getTitle(), game.getUUID()));
					Log.debug("Updated game to " + game.getTitle());
				});
			}
		});

		Log.info("Found " + gameData.size() + " played games");
		return gameData;
	}

	/**
	 * Loops through each page to list all games for source
	 * 
	 * @param currentCount : Current page
	 * @param data         : List of games updated within each loop
	 */
	private void requestGamesDataLoop(final int currentCount, final List<GameData> data) {
		final ConsoleData consoleData = model.getConsoleDataMap().get(getId());
		if (consoleData == null) {
			Log.error("Console data not found for " + getSource() + " (" + getId() + ")");
			return;
		}
		try {
			final String resBody = parseResponse(requestData(TROPHIES_METHOD, "platform[]=" + getPlatformFilter(),
					"per_page=100", "page=" + currentCount));
			final JsonNode node = mapper.readTree(resBody);
			final int newCount = currentCount + 1;
			final int totalCount = node.get("meta").get("total_pages").asInt();
			Log.info("Reading " + currentCount + " / " + totalCount);
			final JsonNode nodeList = node.get("data");
			nodeList.forEach(gameData -> {
				try {
					final GameData d = mapper.readValue(gameData.toString(), GameData.class);
					// Update existing data or create new one
					GameData existingGameData = consoleData.getGameDataMap().get(d.getId());
					if (existingGameData == null) {
						existingGameData = d;
						consoleData.getGameDataMap().put(d.getId(), d);
					}
					existingGameData.setConsoleId(getId());
					existingGameData.setConsoleName(getSource().getName());
					final JsonNode trophies = gameData.get("defined_trophies");
					final int bronze = trophies.get("bronze").asInt();
					final int silver = trophies.get("silver").asInt();
					final int gold = trophies.get("gold").asInt();
					final int platinum = trophies.get("platinum").asInt();
					final int totalTrophies = bronze + silver + gold + platinum;
					d.setTotalAchievements(totalTrophies);
					computeRatioFromTrophies(d, bronze, silver, gold, platinum);
					data.add(existingGameData);
				} catch (final IOException e) {
					Log.error("Cannot read game data", e);
				}
			});
			if (currentCount < totalCount) {
				// Sleep to avoid too many requests
				SleepUtils.sleep(DELAY_MS);
				requestGamesDataLoop(newCount, data);
			}
		} catch (JsonProcessingException e) {
			Log.error("Error reading response body as GameData", e);
		}
	}

	/**
	 * Computes achievement points and unlock percentage based on rarity
	 * 
	 * @param ach
	 * @param rarity
	 */
	protected void computePointsFromAchievementData(final AchievementData ach, final AchievementRarityEnum rarity) {
		// Set points
		ach.setPoints(switch (rarity) {
		case BRONZE -> BRONZE_POINTS;
		case SILVER -> SILVER_POINTS;
		case GOLD -> GOLD_POINTS;
		case PLATINUM -> PLATINUM_POINTS;
		});
		ach.setUnlockPercentage(switch (rarity) {
		case BRONZE -> BRONZE_UNLOCK_PERCENTAGE;
		case SILVER -> SILVER_UNLOCK_PERCENTAGE;
		case GOLD -> GOLD_UNLOCK_PERCENTAGE;
		case PLATINUM -> PLATINUM_UNLOCK_PERCENTAGE;
		});

		computeRealPointsForAchievement(ach);
	}

	/**
	 * Compute game ratio based on trophies difficulty
	 * 
	 * @param gameData
	 * @param bronze
	 * @param silver
	 * @param gold
	 * @param platinum
	 */
	private void computeRatioFromTrophies(final GameData gameData, final int bronze, final int silver, final int gold,
			final int platinum) {
		int achId = 1;
		for (int i = 0; i < bronze; i++) {
			final AchievementData dummyAch = new AchievementData();
			dummyAch.setId(achId++);
			computePointsFromAchievementData(dummyAch, AchievementRarityEnum.BRONZE);
			gameData.getAchievementData().add(dummyAch);
		}
		for (int i = 0; i < silver; i++) {
			final AchievementData dummyAch = new AchievementData();
			dummyAch.setId(achId++);
			computePointsFromAchievementData(dummyAch, AchievementRarityEnum.SILVER);
			gameData.getAchievementData().add(dummyAch);
		}
		for (int i = 0; i < gold; i++) {
			final AchievementData dummyAch = new AchievementData();
			dummyAch.setId(achId++);
			computePointsFromAchievementData(dummyAch, AchievementRarityEnum.GOLD);
			gameData.getAchievementData().add(dummyAch);
		}
		for (int i = 0; i < platinum; i++) {
			final AchievementData dummyAch = new AchievementData();
			dummyAch.setId(achId++);
			computePointsFromAchievementData(dummyAch, AchievementRarityEnum.PLATINUM);
			gameData.getAchievementData().add(dummyAch);
		}

		gameData.setTotalPoints(gameData.getAchievementData().stream().mapToInt(AchievementData::getPoints).sum());
		gameData.setTruePoints(gameData.getAchievementData().stream().mapToInt(AchievementData::getRealPoints).sum());
		gameData.setRatio((double) gameData.getTruePoints() / gameData.getTotalPoints());
	}
}

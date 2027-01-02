package perso.project.standalone;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import com.fasterxml.jackson.core.type.TypeReference;

import io.quarkus.logging.Log;
import jakarta.inject.Inject;
import perso.project.common.AbstractSingleIdRequestService;
import perso.project.model.AchievementData;
import perso.project.model.GameData;
import perso.project.model.enums.CompletionStatusEnum;
import perso.project.model.enums.ConsoleSourceEnum;

/**
 * Class with common methods for standalone consoles (Right now PS3, PSVita,
 * XBox360 and soon PS4)
 */
public abstract class AbstractStandaloneRequestService extends AbstractSingleIdRequestService {
	/**
	 * Parse directory in emulator files to find game achievements files
	 * 
	 */
	protected abstract void parseAchievementsFiles();

	/**
	 * Get list of games for console
	 * 
	 * @return List of games for console
	 */
	protected abstract List<GameData> getGamesData();

	@Inject
	@ConfigProperty(name = "standalone.games.by.ids.path")
	private Path standaloneGamesByIdsPath;

	/**
	 * Gets console games, local data and parses achyievements for already played
	 * games
	 * 
	 * @return
	 */
	public List<GameData> getAllData() {
		Log.info("Getting all " + getSource() + " games");
		getGamesData();
		getLocalData();
		final List<GameData> gameData = model.getConsoleDataMap().get(getId()).getGameDataMap().values().stream()
				.toList();
		Log.info("Processing " + gameData.size() + " " + getSource() + " games");
		parseAchievementsFiles();
		return gameData;
	}

	@Override
	protected GameData parseAchievementData(final GameData gameData) {
		gameData.setTotalAchievements(gameData.getAchievementData().size());
		gameData.setAwardedAchievements(
				(int) gameData.getAchievementData().stream().filter(ach -> ach.isAchieved()).count());

		// Parse completion status
		parseCompletionStatus(gameData);

		// Parse achievements percentage and points
		setGameCompletionPercent(gameData);

		// Parse total achievement data
		gameData.setTotalPoints(gameData.getAchievementData().stream().mapToInt(AchievementData::getPoints).sum());
		gameData.setTruePoints(gameData.getAchievementData().stream().mapToInt(AchievementData::getRealPoints).sum());
		if (gameData.getTotalPoints() != 0) {
			gameData.setRatio((double) gameData.getTruePoints() / gameData.getTotalPoints());
		} else {
			gameData.setRatio(Double.NaN);
		}

		// Parse earned achievement data
		gameData.setEarnedPoints(gameData.getAchievementData().stream().filter(AchievementData::isAchieved)
				.mapToInt(AchievementData::getPoints).sum());
		gameData.setEarnedTruePoints(gameData.getAchievementData().stream().filter(AchievementData::isAchieved)
				.mapToInt(AchievementData::getRealPoints).sum());
		if (gameData.getEarnedPoints() != 0) {
			gameData.setEarnedRatio((double) gameData.getEarnedTruePoints() / gameData.getEarnedPoints());
		} else {
			gameData.setEarnedRatio(0);
		}

		Log.info(gameData.getTitle() + " (" + gameData.getId() + ") for " + gameData.getConsoleName() + " is "
				+ gameData.getCompletionStatus() + " with " + gameData.getAwardedAchievements() + " / "
				+ gameData.getTotalAchievements() + " achievements and " + gameData.getTotalPoints() + " ("
				+ gameData.getTruePoints() + ") points");
		return gameData;
	}

	/**
	 * Sets completion status based on number of local database and number of
	 * achievements awarded
	 * 
	 * @param gameData
	 * @return Updated game data
	 */
	public GameData parseCompletionStatus(final GameData gameData) {
		if (gameData.getCompletionStatus() == null) {
			Log.error("Game " + gameData.getTitle() + " has null completion status");
			return gameData;
		}
		// If beaten or mastered, already set by other methods
		if (!gameData.isLocalData()) {
			if (gameData.getTotalAchievements() == 0) {
				gameData.setCompletionStatus(CompletionStatusEnum.NO_ACHIEVEMENTS);
			} else if (gameData.getAwardedAchievements() == gameData.getTotalAchievements()) {
				gameData.setCompletionStatus(CompletionStatusEnum.MASTERED);
			} else if (gameData.getAwardedAchievements() > 0) {
				gameData.setCompletionStatus(CompletionStatusEnum.TRIED);
			}
		}
		setGameCompletionPercent(gameData);
		return gameData;
	}

	/**
	 * Gets game ids based on UUID if stored in local data file
	 */
	protected void readStandaloneGamesByIds() {
		try {
			final Map<ConsoleSourceEnum, Map<String, String>> values = mapper.readValue(
					standaloneGamesByIdsPath.toFile(),
					new TypeReference<Map<ConsoleSourceEnum, Map<String, String>>>() {
					});
			model.getStandaloneGamesByIds().clear();
			values.forEach(model.getStandaloneGamesByIds()::put);
		} catch (final IOException e) {
			Log.error("Cannot read file at " + standaloneGamesByIdsPath, e);
		}
	}
}

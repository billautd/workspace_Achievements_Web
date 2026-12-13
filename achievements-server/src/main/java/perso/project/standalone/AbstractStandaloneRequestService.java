package perso.project.standalone;

import java.util.List;

import io.quarkus.logging.Log;
import perso.project.model.ConsoleData;
import perso.project.model.GameData;
import perso.project.model.enums.CompletionStatusEnum;
import perso.project.utils.AbstractSingleIdRequestService;

public abstract class AbstractStandaloneRequestService extends AbstractSingleIdRequestService {
	protected abstract void parseAchievements(final List<GameData> gameData);

	protected abstract void getGamesData();

	public List<GameData> getAllData() {
		Log.info("Getting all " + getSource() + " games");
		getGamesData();
		getLocalData();
		final List<GameData> gameData = model.getConsoleDataMap().get(getId()).getGameDataMap().values().stream()
				.toList();
		Log.info("Processing " + gameData.size() + " " + getSource() + " games");
		parseAchievements(gameData);
		return gameData;
	}

	@Override
	public List<ConsoleData> getConsoleIds() {
		ConsoleData saConsoleData;
		if (!model.getConsoleDataMap().containsKey(getId())) {
			Log.info("Getting " + getSource() + " console data");
			saConsoleData = new ConsoleData();
			saConsoleData.setActive(true);
			saConsoleData.setGameSystem(true);
			saConsoleData.setId(getId());
			saConsoleData.setName(getSource().getName());
			saConsoleData.setSource(getSource());
			model.getConsoleDataMap().put(saConsoleData.getId(), saConsoleData);
		} else {
			saConsoleData = model.getConsoleDataMap().get(getId());
		}
		return List.of(saConsoleData);
	}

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
		setGameAchievementPercent(gameData);
		return gameData;
	}
}

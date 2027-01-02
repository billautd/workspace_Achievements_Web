package perso.project.common;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;

import io.quarkus.logging.Log;
import perso.project.model.ConsoleData;
import perso.project.model.GameData;
import perso.project.model.LocalGameData;
import perso.project.model.enums.CompletionStatusEnum;

/**
 * Class with common methods for request services managing one console
 */
public abstract class AbstractSingleIdRequestService extends AbstractRequestService {
	/**
	 * @return Console id
	 */
	protected abstract int getId();

	/**
	 * @return Path to local data for beaten and mastered games.
	 */
	protected abstract Path getLocalDataPath();

	/**
	 * Adds console to console data map
	 */
	@Override
	public List<ConsoleData> getConsoleIds() {
		ConsoleData consoleData;
		if (!model.getConsoleDataMap().containsKey(getId())) {
			Log.info("Getting " + getSource() + " console data");
			consoleData = new ConsoleData();
			consoleData.setActive(true);
			consoleData.setGameSystem(true);
			consoleData.setId(getId());
			consoleData.setName(getSource().getName());
			consoleData.setSource(getSource());
			model.getConsoleDataMap().put(consoleData.getId(), consoleData);
		} else {
			consoleData = model.getConsoleDataMap().get(getId());
		}
		return List.of(consoleData);
	}

	/**
	 * Reads local data path and updates database
	 * 
	 * @return Map with key being game id and value being LocalGameData
	 */
	public Map<Integer, LocalGameData> getLocalData() {
		Log.info("Reading " + getLocalDataPath());
		final List<LocalGameData> localData = new ArrayList<>();
		try (final FileInputStream fis = new FileInputStream(getLocalDataPath().toFile())) {
			final Map<Integer, LocalGameData> data = mapper.readValue(fis,
					new TypeReference<Map<Integer, LocalGameData>>() {
					});
			data.entrySet().forEach(e -> {
				final int gameId = e.getKey();
				GameData gameData = model.getConsoleDataMap().get(getId()).getGameDataMap().get(gameId);
				if (gameData == null) {
					gameData = new GameData();
					gameData.setTitle(e.getValue().getName());
					gameData.setId(gameId);
					gameData.setConsoleId(getId());
					gameData.setConsoleName(getSource().getName());
				}
				gameData.setLocalData(true);
				gameData.setCompletionStatus(e.getValue().getStatus());
				parseAchievementData(gameData);

				model.getConsoleDataMap().get(getId()).getGameDataMap().put(gameId, gameData);
				localData.add(e.getValue());
			});
			return data;
		} catch (IOException e) {
			Log.error("Error reading local data", e);
			return null;
		}
	}

	/**
	 * Add game to local database if it has no achievements or is standalone
	 * 
	 * @param gameId
	 * @param status
	 */
	protected void addToLocalDatabase(final int gameId, final CompletionStatusEnum status) {
		Log.info("Add " + getSource() + " game " + gameId + " as " + status);

		final Map<Integer, LocalGameData> localData = new TreeMap<Integer, LocalGameData>(getLocalData());
		GameData gameData = model.getConsoleDataMap().get(getId()).getGameDataMap().get(gameId);
		localData.put(gameId, new LocalGameData(gameData.getTitle(), status));

		try {
			mapper.writer(new DefaultPrettyPrinter()).writeValue(getLocalDataPath().toFile(), localData);
		} catch (IOException e) {
			Log.error("Cannot write to " + getLocalDataPath());
		}
	}

	/**
	 * Remove game from local database if it has no achievements or is standalone
	 * 
	 * @param gameId
	 * @param status
	 */
	protected void removeFromLocalDatabase(final int gameId) {
		Log.info("Remove " + getSource() + " game " + gameId);

		final Map<Integer, LocalGameData> localData = new TreeMap<Integer, LocalGameData>(getLocalData());
		final LocalGameData localGameData = localData.get(gameId);
		if (localGameData == null) {
			Log.error(getSource() + " game " + gameId + " not found");
			return;
		}
		localData.remove(gameId);

		try {
			mapper.writer(new DefaultPrettyPrinter()).writeValue(getLocalDataPath().toFile(), localData);
		} catch (IOException e) {
			Log.error("Cannot write to " + getLocalDataPath());
		}
	}

	public void setGameAsBeaten(final int gameId) {
		addToLocalDatabase(gameId, CompletionStatusEnum.BEATEN);
	}

	public void setGameAsMastered(final int gameId) {
		addToLocalDatabase(gameId, CompletionStatusEnum.MASTERED);
	}

	public void removeGameFromBeaten(final int gameId) {
		removeFromLocalDatabase(gameId);
	}

	public void removeGameFromMastered(final int gameId) {
		removeFromLocalDatabase(gameId);
	}
}

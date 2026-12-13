package perso.project.ps4;

import java.nio.file.Path;
import java.util.List;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import perso.project.model.GameData;
import perso.project.model.Model;
import perso.project.model.enums.ConsoleSourceEnum;
import perso.project.standalone.AbstractPSNRequestService;

@ApplicationScoped
public class PS4RequestService extends AbstractPSNRequestService {

	@Inject
	@ConfigProperty(name = "ps4.local.data.path")
	private Path ps4LocalDataPath;

	@Override
	protected void parseAchievements(List<GameData> gameData) {

	}

	@Override
	protected int getId() {
		return Model.PS4_CONSOLE_ID;
	}

	@Override
	protected Path getLocalDataPath() {
		return ps4LocalDataPath;
	}

	@Override
	protected GameData parseAchievementData(GameData gameData) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.PS4;
	}

	@Override
	protected String getPlatformFilter() {
		return "PS4";
	}

	public GameData getFullGameData(final int gameId) {
		Log.info("Getting full game data for PS4 game " + gameId);
		final GameData existingGameData = model.getConsoleDataMap().get(Model.PS4_CONSOLE_ID).getGameDataMap()
				.get(gameId);
		if (existingGameData == null) {
			Log.error("No PS4 game found for id " + gameId);
			return null;
		}

//		// First, re-read local files
//		getLocalData();
//
//		parseAchievements(
//				model.getConsoleDataMap().get(Model.PS3_CONSOLE_ID).getGameDataMap().values().stream().toList());
//		// Set local images as base64
//		parseImages(existingGameData);

		return existingGameData;
	}

}

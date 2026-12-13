package perso.project.standalone;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.commons.io.FilenameUtils;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import com.fasterxml.jackson.core.type.TypeReference;

import io.quarkus.logging.Log;
import jakarta.inject.Inject;
import perso.project.model.GameData;
import perso.project.model.enums.ConsoleSourceEnum;

public abstract class AbstractHTMLStandaloneRequestService extends AbstractStandaloneRequestService {
	static final String HTM_EXTENSION = "htm";
	protected int id = 1;

	@Inject
	@ConfigProperty(name = "standalone.games.by.ids.path")
	private Path standaloneGamesByIdsPath;

	protected abstract Path getHTMLPath();

	protected abstract void parseDocument(final File htmlFile, final List<GameData> gameData, final Document document);

	@Override
	public List<GameData> getAllData() {
		Log.info("Getting all " + getSource() + " games");
		getGameDataFromHTML(getHTMLPath());
		getLocalData();
		final List<GameData> gameData = model.getConsoleDataMap().get(getId()).getGameDataMap().values().stream()
				.toList();
		Log.info("Processing " + gameData.size() + " " + getSource() + " games");
		parseAchievements(gameData);
		return gameData;
	}

	public List<GameData> getGameDataFromHTML(final Path pathToFolder) {
		id = 1;
		final List<GameData> gameData = new ArrayList<>();
		for (final File htmlFile : pathToFolder.toFile().listFiles()) {
			if (!FilenameUtils.getExtension(htmlFile.getName()).equals(HTM_EXTENSION)) {
				continue;
			}
			Document doc;
			try {
				Log.info("Reading " + htmlFile.getName());
				doc = Jsoup.parse(htmlFile);
				parseDocument(htmlFile, gameData, doc);
			} catch (IOException e) {
				Log.error("Cannot parse htmlFile " + htmlFile.getName());
				continue;
			}
		}
		return gameData;
	}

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

	@Override
	protected void getGamesData() {
		// Nothing
	}
}

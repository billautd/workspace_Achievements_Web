package perso.project.standalone;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.io.FilenameUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import io.quarkus.logging.Log;
import perso.project.model.GameData;

/**
 * Class with commoin methods with data stored as local HTML files (right now,
 * only Xbox360)
 */
public abstract class AbstractHTMLStandaloneRequestService extends AbstractStandaloneRequestService {
	static final String HTM_EXTENSION = "htm";
	protected int id = 1;

	protected abstract Path getHTMLPath();

	protected abstract void parseDocument(final File htmlFile, final List<GameData> gameData, final Document document);

	@Override
	public List<GameData> getGamesData() {
		id = 1;
		final List<GameData> gameData = new ArrayList<>();
		for (final File htmlFile : getHTMLPath().toFile().listFiles()) {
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

}

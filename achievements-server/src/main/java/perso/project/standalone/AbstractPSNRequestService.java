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
import perso.project.model.ConsoleData;
import perso.project.model.GameData;
import perso.project.utils.SleepUtils;

public abstract class AbstractPSNRequestService extends AbstractStandaloneRequestService {
	static final String MAIN_URI = "https://api.psray.net/";

	static final String TROPHIES_METHOD = "trophies";

	static final int DELAY_MS = 5000;
	static final String PSN_UUID_FORMAT = "{0} ({1})";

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

	@Override
	protected void getGamesData() {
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
		gameData.forEach(data -> {
			final ConsoleData consoleData = model.getConsoleDataMap().get(data.getConsoleId());
			if (consoleData == null) {
				Log.error("Console data not found for " + data.getConsoleName() + " (" + data.getConsoleId() + ")");
				return;
			}

			if (!consoleData.getGameDataMap().containsKey(data.getId())) {
				consoleData.getGameDataMap().put(data.getId(), data);
			}
		});
	}

	private void requestGamesDataLoop(final int currentCount, final List<GameData> data) {
		try {
			final String resBody = parseResponse(requestData(TROPHIES_METHOD, "platform[]=" + getPlatformFilter(),
					"per_page=100", "page=" + currentCount));
			final JsonNode node = mapper.readTree(resBody);
			final int newCount = currentCount + 1;
			final int totalCount = node.get("meta").get("total_pages").asInt();
			Log.info("Reading " + currentCount + " / " + totalCount);
			final JsonNode nodeList = node.get("data");
			nodeList.forEach(gameData -> {
				GameData d;
				try {
					d = mapper.readValue(gameData.toString(), GameData.class);
					d.setConsoleId(getId());
					d.setConsoleName(getSource().getName());
					final JsonNode trophies = gameData.get("defined_trophies");
					final int totalTrophies = trophies.get("bronze").asInt() + trophies.get("silver").asInt()
							+ trophies.get("gold").asInt() + trophies.get("platinum").asInt();
					d.setTotalAchievements(totalTrophies);
					data.add(d);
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
}

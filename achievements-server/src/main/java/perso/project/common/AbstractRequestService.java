package perso.project.common;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;

import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import io.quarkus.logging.Log;
import jakarta.inject.Inject;
import perso.project.model.AchievementData;
import perso.project.model.ConsoleData;
import perso.project.model.GameData;
import perso.project.model.MainModel;
import perso.project.model.enums.ConsoleSourceEnum;
import perso.project.utils.LoggingUtils;

/**
 * Class with common methods for all request services
 */
public abstract class AbstractRequestService {
	protected ObjectMapper mapper;
	protected XmlMapper xmlMapper;
	private static final HttpClient CLIENT = HttpClient.newBuilder().build();

	@Inject
	protected MainModel model;

	/**
	 * @return Console source
	 */
	protected abstract ConsoleSourceEnum getSource();

	/**
	 * Updates achievements total, completion percentages, points for game and
	 * achievements and ratio
	 * 
	 * @param gameData
	 * @return Updated game data
	 */
	protected abstract GameData parseAchievementData(final GameData gameData);

	protected AbstractRequestService() {
		setupMapper();
	}

	/**
	 * Setup Object mapper with correct parameters
	 * 
	 * @return
	 */
	ObjectMapper setupMapper() {
		mapper = JsonMapper.builder().addModule(new JavaTimeModule())
				.configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS, true).build();
		xmlMapper = new XmlMapper();
		return mapper;
	}

	public ObjectMapper getMapper() {
		return mapper;
	}

	public XmlMapper getXmlMapper() {
		return xmlMapper;
	}

	/**
	 * @return Console data for source
	 */
	public abstract List<ConsoleData> getConsoleIds();

	/**
	 * Creates the HTTP request for given uri
	 * 
	 * @param uri
	 * @return HttpResponse for request
	 */
	protected HttpResponse<String> requestHttpURI(final URI uri) {
		Log.info("Creating request for URI : " + uri.toString());
		final HttpRequest request = HttpRequest.newBuilder(uri).build();
		try {
			return CLIENT.send(request, BodyHandlers.ofString());
		} catch (IOException | InterruptedException e) {
			Log.error("Error creating requesting uri " + uri.toString(), e);
			return null;
		}
	}

	/**
	 * Parses String from HttpResponse
	 * 
	 * @param response : HttpResponse
	 * @return String in response
	 * @throws IllegalStateException
	 */
	protected String parseResponse(final HttpResponse<String> response) throws IllegalStateException {
		if (response == null) {
			Log.error("Response is null");
			throw new IllegalStateException("HttpResponse is null");
		}
		final String body = response.body();
		LoggingUtils.prettyPrint(mapper, body);
		return body;
	}

	/**
	 * Updates game percent from status and achievements awarded
	 * 
	 * @param gameData
	 */
	protected void setGameCompletionPercent(final GameData gameData) {
		// If game with progress but no achievements, set arbitrary percentage
		if (gameData.getTotalAchievements() == 0) {
			switch (gameData.getCompletionStatus()) {
			case BEATEN:
				gameData.setPercent(50d);
				break;
			case MASTERED:
				gameData.setPercent(100d);
				break;
			default:
				gameData.setPercent(0d);
				break;
			}
		}
		// If game with achievements, set real completion percentage
		else {
			gameData.setPercent(Math.round(100 * gameData.getAwardedAchievements() / gameData.getTotalAchievements()));
		}
	}

	protected void computeRealPointsForAchievement(final AchievementData ach) {
		// Retro achievements formula
		// p = points
		// a = achievers
		// t = total users who have played the game
		// r = 0.6
		// RP = p * r + ( p * ( t / a ) * ( 1 - r ) )
		// This formula is the same but replaces t / a by 100/percentage
		double ratio = 0.6;
		int truePoints = (int) Math
				.round((ach.getPoints() * ratio) + ach.getPoints() * (100 / ach.getUnlockPercentage()) * (1 - ratio));
		ach.setRealPoints(truePoints);
	}
}

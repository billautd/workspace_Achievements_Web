package perso.project.steam;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import in.dragonbra.javasteam.protobufs.steamclient.SteammessagesAuthSteamclient.EAuthTokenPlatformType;
import in.dragonbra.javasteam.steam.authentication.AuthPollResult;
import in.dragonbra.javasteam.steam.authentication.AuthSessionDetails;
import in.dragonbra.javasteam.steam.authentication.AuthenticationException;
import in.dragonbra.javasteam.steam.authentication.CredentialsAuthSession;
import in.dragonbra.javasteam.steam.authentication.UserConsoleAuthenticator;
import in.dragonbra.javasteam.steam.steamclient.SteamClient;
import in.dragonbra.javasteam.steam.steamclient.callbackmgr.CallbackManager;
import in.dragonbra.javasteam.steam.steamclient.callbacks.ConnectedCallback;
import in.dragonbra.javasteam.steam.steamclient.callbacks.DisconnectedCallback;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import perso.project.model.AchievementData;
import perso.project.model.ConsoleData;
import perso.project.model.GameData;
import perso.project.model.Model;
import perso.project.model.enums.CompletionStatusEnum;
import perso.project.model.enums.ConsoleSourceEnum;
import perso.project.utils.AbstractSingleIdRequestService;

@ApplicationScoped
public class SteamRequestService extends AbstractSingleIdRequestService {
	static final int RETRY_MAX = 5;
	private int retryIndex = 1;

	static final String STEAM_API_KEY_KEY = "STEAM_API_KEY";

	static final String MAIN_URI = "https://api.steampowered.com/";

	static final String PLAYER_SERVICE = "IPlayerService";
	static final String CLIENT_SERVICE = "IClientCommService";
	static final String STEAM_USER_STATS = "ISteamUserStats";

	static final String OWNED_GAMES_METHOD = "GetOwnedGames";
	static final String CLIENT_APP_LIST_METHOD = "GetClientAppList";
	static final String PLAYER_ACHIEVEMENTS_METHOD = "GetPlayerAchievements";
	static final String GAME_SCHEMA_METHOD = "GetSchemaForGame";
	static final String PERCENTAGES_METHOD = "GetGlobalAchievementPercentagesForApp";
	static final String APPDETAILS_URL = "https://store.steampowered.com/api/appdetails?appids=";

	static final String V001 = "v001";
	static final String V002 = "v002";

	static final String IMAGE_URL = "http://media.steampowered.com/steamcommunity/public/images/apps/";
	static final String IMAGE_URL_SUFFIX = ".jpg";

	static final String OLD_ACH_URL = "https://steamcdn-a.akamaihd.net/steamcommunity/public";
	static final String NEW_ACH_URL = "https://shared.fastly.steamstatic.com/community_assets";

	boolean isJavaSteamRunning = false;
	String accessToken;

	static final int LICENSES_STEP = 500;
	static final int LICENSES_DELAY_MS = 1000;

	@Inject
	@ConfigProperty(name = "steam.id")
	String steamId;
	@Inject
	@ConfigProperty(name = "steam.username")
	String steamUsername;
	@Inject
	@ConfigProperty(name = "steam.password")
	String steamPassword;
	@Inject
	@ConfigProperty(name = "steam.local.data.path")
	private java.nio.file.Path steamLocalDataPath;
	@Inject
	@ConfigProperty(name = "steam.access.token.path")
	private java.nio.file.Path steamAccessTokenPath;

	/**
	 * Creates <b>blocking</b> HTTP request
	 * 
	 * @param method
	 * @param params
	 * @return
	 */
	HttpResponse<String> requestData(final String service, final String method, final String version,
			final String... params) {
		final String steamApiKey = System.getenv(STEAM_API_KEY_KEY);
		if (steamApiKey == null) {
			Log.error("Steam API Key not defined as environment variable");
			return null;
		}
		try {
			final StringBuilder uriString = new StringBuilder();
			uriString.append(MAIN_URI).append(service).append("/").append(method).append("/").append(version)
					.append("/").append("?").append("key=").append(steamApiKey).append("&steamid=").append(steamId);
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

	void getExistingAccessToken() {
		// Read existing token
		Log.info("Reading existing access token");
		try (final FileInputStream fis = new FileInputStream(steamAccessTokenPath.toFile())) {
			accessToken = new String(fis.readAllBytes());
		} catch (final IOException e) {
			Log.error("Cannot get existing access token", e);
		}
	}

	void getNewAccessToken() {
		Log.warn("Getting new Steam access token");

		final SteamClient client = new SteamClient();
		client.connect();

		isJavaSteamRunning = true;

		final CallbackManager callbackManager = new CallbackManager(client);
		callbackManager.subscribe(ConnectedCallback.class, cb -> {
			Log.info("Connected to client " + cb.getJobID() + ", logging in...");
			final AuthSessionDetails d = new AuthSessionDetails();
			d.username = steamUsername;
			d.password = steamPassword;
			d.persistentSession = true;
			d.platformType = EAuthTokenPlatformType.k_EAuthTokenPlatformType_SteamClient;
			// Steam Guard prompt
			d.authenticator = new UserConsoleAuthenticator();

			CredentialsAuthSession session;
			try {
				session = client.getAuthentication().beginAuthSessionViaCredentials(d).toCompletableFuture().get();
				AuthPollResult result = session.pollingWaitForResult().toCompletableFuture().get();
				accessToken = result.getAccessToken();
			} catch (InterruptedException | ExecutionException | AuthenticationException e) {
				Log.error("Cannot get client credentials", e);
				return;
			}

			try (final FileOutputStream fos = new FileOutputStream(steamAccessTokenPath.toFile())) {
				fos.write(accessToken.getBytes());
				Log.info("Access token updated successfully");
			} catch (final IOException e) {
				Log.error("Cannot write token to file", e);
			}
		});
		callbackManager.subscribe(DisconnectedCallback.class, cb -> {
			Log.info("Disconnected from client " + cb.getJobID());
			isJavaSteamRunning = false;
		});
		Thread t = new Thread(() -> {
			while (isJavaSteamRunning) {
				callbackManager.runWaitCallbacks(1000L);
			}
		}, "steam-callbacks");
		t.setDaemon(true);
		t.start();
	}

	@Override
	public List<ConsoleData> getConsoleIds() {
		ConsoleData steamConsoleData;
		if (!model.getConsoleDataMap().containsKey(Model.STEAM_CONSOLE_ID)) {
			Log.info("Getting Steam console data");
			steamConsoleData = new ConsoleData();
			steamConsoleData.setActive(true);
			steamConsoleData.setGameSystem(true);
			steamConsoleData.setId(Model.STEAM_CONSOLE_ID);
			steamConsoleData.setName(ConsoleSourceEnum.STEAM.getName());
			steamConsoleData.setSource(ConsoleSourceEnum.STEAM);
			model.getConsoleDataMap().put(steamConsoleData.getId(), steamConsoleData);
		} else {
			steamConsoleData = model.getConsoleDataMap().get(Model.STEAM_CONSOLE_ID);
		}
		return List.of(steamConsoleData);
	}

	public List<GameData> getOwnedGames() {
		Log.info("Getting all Steam owned games");

		try {
			// ClientAppList has all games, even free ones but less details
			getExistingAccessToken();
			final String clientResBody = parseResponse(requestData(CLIENT_SERVICE, CLIENT_APP_LIST_METHOD, V001,
					"access_token=" + accessToken, "fields=games"));
			final JsonNode node = mapper.readTree(clientResBody);
			final JsonNode gameDataNode = node.get("response").get("apps");
			gameDataNode.forEach(n -> {
				final int id = n.get("appid").asInt();
				// Ignore games already setup before
				final GameData data = new GameData();
				data.setId(id);
				data.setTitle(n.get("app").asText());
				model.getConsoleDataMap().get(Model.STEAM_CONSOLE_ID).getGameDataMap().put(data.getId(), data);
			});
			Log.info("Found " + gameDataNode.size() + " games for Steam");
		} catch (JsonProcessingException e) {
			Log.error("Error reading response body as GameData", e);
			return null;
		}

		try {
			// OwnedGames has image URL
			final String ownedGamesResBody = parseResponse(requestData(PLAYER_SERVICE, OWNED_GAMES_METHOD, V001,
					"format=json", "include_appinfo=1", "include_played_free_games=1", "skip_unvetted_apps=0"));
			final JsonNode node = mapper.readTree(ownedGamesResBody);
			final String gameDataBody = node.get("response").get("games").toString();
			final List<GameData> gameData = mapper.readValue(gameDataBody, new TypeReference<List<GameData>>() {
			});
			gameData.forEach(data -> {
				data.setImageURL(
						IMAGE_URL + Integer.toString(data.getId()) + "/" + data.getImageURL() + "/" + IMAGE_URL_SUFFIX);
				model.getConsoleDataMap().get(Model.STEAM_CONSOLE_ID).getGameDataMap().put(data.getId(), data);
			});
		} catch (JsonProcessingException e) {
			Log.error("Error reading response body as GameData", e);
			return null;
		}

		model.getConsoleDataMap().get(Model.STEAM_CONSOLE_ID).getGameDataMap().values().forEach(g -> {
			g.setConsoleId(Model.STEAM_CONSOLE_ID);
			g.setConsoleName("Steam");
		});

		return model.getConsoleDataMap().get(Model.STEAM_CONSOLE_ID).getGameDataMap().values().stream().toList();
	}

	public GameData getSimpleGameData(final int gameId) {
		Log.info("Getting simple game data for Steam game " + gameId);
		final GameData existingGameData = model.getConsoleDataMap().get(Model.STEAM_CONSOLE_ID).getGameDataMap()
				.get(gameId);
		if (existingGameData == null) {
			Log.error("No Steam game found for id " + gameId);
			return null;
		}

		getAchievements(gameId);
		setPercentageData(existingGameData);
		parseAchievementData(existingGameData);

		return existingGameData;
	}

	public GameData getFullGameData(final int gameId) {
		Log.info("Getting full game data for Steam game " + gameId);
		final GameData existingGameData = model.getConsoleDataMap().get(Model.STEAM_CONSOLE_ID).getGameDataMap()
				.get(gameId);
		if (existingGameData == null) {
			Log.error("No Steam game found for id " + gameId);
			return null;
		}

		// First, re-read local files
		getLocalData();

		getAchievements(gameId);
		setAchievementData(existingGameData);
		setPercentageData(existingGameData);
		setImageURL(existingGameData);
		parseAchievementData(existingGameData);

		return existingGameData;
	}

	/**
	 * Gets which achievement user has unlocked
	 * 
	 * @param gameId
	 * @return
	 */
	private GameData getAchievements(final int gameId) {
		Log.info("Getting achievements for Steam game " + gameId);
		final GameData existingGameData = model.getConsoleDataMap().get(Model.STEAM_CONSOLE_ID).getGameDataMap()
				.get(gameId);
		if (existingGameData == null) {
			Log.error("No Steam game found for id " + gameId);
			return null;
		}

		try {
			final String resBody = parseResponse(
					requestData(STEAM_USER_STATS, PLAYER_ACHIEVEMENTS_METHOD, V001, "appid=" + gameId));
			final JsonNode node = mapper.readTree(resBody);
			final JsonNode achievementsNode = node.get("playerstats").get("achievements");
			if (achievementsNode == null) {
				// No achievements
				Log.info("Found no achievements for Steam game " + existingGameData.getTitle() + " (" + gameId + ")");
			} else {
				final String dataBody = achievementsNode.toString();
				final List<AchievementData> achievementData = mapper.readValue(dataBody,
						new TypeReference<List<AchievementData>>() {
						});
				existingGameData.getAchievementData().clear();
				existingGameData.getAchievementData().addAll(achievementData);
			}
			retryIndex = 1;
			return existingGameData;
		} catch (JsonProcessingException e) {
			Log.error("Error reading response body as GameData", e);
			if (retryIndex > RETRY_MAX) {
				Log.error("Out of retries for " + existingGameData.getId());
				return null;
			} else {
				Log.error("Retrying for " + existingGameData.getId() + " => " + retryIndex + " / " + RETRY_MAX + "...");
				retryIndex++;
				return getAchievements(gameId);
			}
		}
	}

	/**
	 * Gets description and icons for each achievement
	 * 
	 * @param gameData
	 * @return
	 */
	private GameData setAchievementData(final GameData gameData) {
		try {
			// Game schema
			final String schemaResBody = parseResponse(
					requestData(STEAM_USER_STATS, GAME_SCHEMA_METHOD, V002, "appid=" + gameData.getId()));
			final JsonNode node = mapper.readTree(schemaResBody);
			final JsonNode gameNode = node.get("game").get("availableGameStats");
			// No achievements
			if (gameNode == null) {
				Log.info("Game " + gameData.getTitle() + " " + (gameData.getId()) + " has no achievements. Returning");
				return gameData;
			}
			final JsonNode achievementsNode = gameNode.get("achievements");
			if (achievementsNode == null) {
				// No achievements
				Log.info("Found no achievements for Steam game " + gameData.getTitle() + " (" + gameData.getId() + ")");
			} else {
				final String dataBody = achievementsNode.toString();
				final List<AchievementData> achievementData = mapper.readValue(dataBody,
						new TypeReference<List<AchievementData>>() {
						});
				achievementData.forEach(ach -> {
					final Optional<AchievementData> existingAchievement = gameData.getAchievementData().stream()
							.filter(existingAch -> existingAch.getName().equals(ach.getName())).findFirst();
					AchievementData achievement;
					if (existingAchievement.isEmpty()) {
						achievement = ach;
					} else {
						achievement = existingAchievement.get();
					}
					// Update data from existing achievement
					achievement.setDisplayName(ach.getDisplayName());
					achievement.setDescription(ach.getDescription());

					// URL for achievements icon has changed in Steam backend but not all games have
					// updated their URLS
					String iconLockedURL = ach.getIconLockedURL().replace(OLD_ACH_URL, NEW_ACH_URL);
					String iconUnlockedURL = ach.getIconUnlockedURL().replace(OLD_ACH_URL, NEW_ACH_URL);

					achievement.setIconLockedURL(iconLockedURL);
					achievement.setIconUnlockedURL(iconUnlockedURL);
					achievement.setHidden(ach.isHidden());
					if (existingAchievement.isEmpty()) {
						gameData.getAchievementData().add(achievement);
					}
					achievement.setDisplayOrder(gameData.getAchievementData().indexOf(achievement));
					achievement.setId(achievement.getDisplayOrder());
				});
			}
			retryIndex = 1;
		} catch (JsonProcessingException e) {
			Log.error("Error reading response body as AchievevementData", e);
			if (retryIndex > RETRY_MAX) {
				Log.error("Out of retries for " + gameData.getId());
				return null;
			} else {
				Log.error("Retrying for " + gameData.getId() + " => " + retryIndex + " / " + RETRY_MAX + "...");
				retryIndex++;
				return setAchievementData(gameData);
			}
		}
		return gameData;
	}

	/**
	 * Gets unlock percentage data for all achievements
	 * 
	 * @param gameData
	 * @return
	 */
	private GameData setPercentageData(final GameData gameData) {
		if (gameData.getAchievementData().isEmpty()) {
			Log.info("No achievements for Steam game " + gameData.getTitle() + " (" + gameData.getId() + "). Ignoring");
			return gameData;
		}

		try {
			// Unlock rates
			final String percentagesResBody = parseResponse(
					requestData(STEAM_USER_STATS, PERCENTAGES_METHOD, V002, "gameid=" + gameData.getId()));
			final JsonNode node = mapper.readTree(percentagesResBody);
			final JsonNode achievementsNode = node.get("achievementpercentages");
			if (achievementsNode == null) {
				// No achievements
				Log.info("Found no achievements for Steam game " + gameData.getTitle() + " (" + gameData.getId() + ")");
			} else {
				final String dataBody = achievementsNode.get("achievements").toString();
				final List<AchievementData> achievementData = mapper.readValue(dataBody,
						new TypeReference<List<AchievementData>>() {
						});
				achievementData.forEach(ach -> {
					final Optional<AchievementData> existingAchievement = gameData.getAchievementData().stream()
							.filter(existingAch -> existingAch.getName().equals(ach.getName())).findFirst();
					AchievementData achievement;
					if (existingAchievement.isEmpty()) {
						achievement = ach;
					} else {
						achievement = existingAchievement.get();
					}
					// Update data from existing achievement
					achievement.setUnlockPercentage(ach.getUnlockPercentage());
					if (existingAchievement.isEmpty()) {
						gameData.getAchievementData().add(ach);
					}
				});
			}
			retryIndex = 1;
		} catch (JsonProcessingException e) {
			Log.error("Error reading response body as AchievevementData", e);
			if (retryIndex > RETRY_MAX) {
				Log.error("Out of retries for " + gameData.getId());
				return null;
			} else {
				Log.error("Retrying for " + gameData.getId() + " => " + retryIndex + " / " + RETRY_MAX + "...");
				retryIndex++;
				return setPercentageData(gameData);
			}
		}
		return gameData;
	}

	/**
	 * Gets game header image
	 * 
	 * @param gameData
	 * @return
	 */
	private GameData setImageURL(final GameData gameData) {
		try {
			final String schemaResBody = parseResponse(requestHttpURI(URI.create(APPDETAILS_URL + gameData.getId())));
			final JsonNode node = mapper.readTree(schemaResBody);
			final JsonNode gameNode = node.get(Integer.toString(gameData.getId()));
			if (!gameNode.get("success").asBoolean()) {
				Log.info("No image for game " + gameData.getTitle() + " (" + gameData.getId() + " )");
				return gameData;
			}
			final String headerImageURL = gameNode.get("data").get("header_image").asText();
			gameData.setImageURL(headerImageURL);
			retryIndex = 1;
		} catch (JsonProcessingException e) {
			Log.error("Error reading response body as GameData", e);
			if (retryIndex > RETRY_MAX) {
				Log.error("Out of retries for " + gameData.getId());
				return null;
			} else {
				Log.error("Retrying for " + gameData.getId() + " => " + retryIndex + " / " + RETRY_MAX + "...");
				retryIndex++;
				return setImageURL(gameData);
			}
		}
		return gameData;
	}

	@Override
	protected GameData parseAchievementData(final GameData gameData) {
		gameData.setTotalAchievements(gameData.getAchievementData().size());
		gameData.setAwardedAchievements(
				(int) gameData.getAchievementData().stream().filter(ach -> ach.isAchieved()).count());

		// Check if already set by Steam beaten and SteamMastered files
		// If beaten or mastered, already set by other methodso
		if (!gameData.isLocalData()) {
			if (gameData.getTotalAchievements() == 0) {
				gameData.setCompletionStatus(CompletionStatusEnum.NO_ACHIEVEMENTS);
			} else if (gameData.getAwardedAchievements() == gameData.getTotalAchievements()) {
				gameData.setCompletionStatus(CompletionStatusEnum.MASTERED);
			} else if (gameData.getAwardedAchievements() > 0) {
				gameData.setCompletionStatus(CompletionStatusEnum.TRIED);
			}
		}

		// Parse achievements percentage and points
		setGameAchievementPercent(gameData);
		gameData.getAchievementData().forEach(ach -> parseAchievementPoints(gameData, ach));

		// Parse total achievement data
		gameData.setTotalPoints(gameData.getAchievementData().stream().mapToInt(AchievementData::getPoints).sum());
		gameData.setTruePoints(gameData.getAchievementData().stream().mapToInt(AchievementData::getRealPoints).sum());
		if (gameData.getTotalPoints() != 0) {
			gameData.setRatio((double) gameData.getTruePoints() / gameData.getTotalPoints());
		} else {
			gameData.setRatio(1);
		}

		// Parse earned achievement data
		gameData.setEarnedPoints(gameData.getAchievementData().stream().filter(AchievementData::isAchieved)
				.mapToInt(AchievementData::getPoints).sum());
		gameData.setEarnedTruePoints(gameData.getAchievementData().stream().filter(AchievementData::isAchieved)
				.mapToInt(AchievementData::getRealPoints).sum());
		if (gameData.getEarnedPoints() != 0) {
			gameData.setEarnedRatio((double) gameData.getEarnedTruePoints() / gameData.getEarnedPoints());
		} else {
			gameData.setEarnedRatio(1);
		}

		Log.info(gameData.getTitle() + " (" + gameData.getId() + ") for Steam is " + gameData.getCompletionStatus()
				+ " with " + gameData.getAwardedAchievements() + " / " + gameData.getTotalAchievements()
				+ " achievements and " + gameData.getTotalPoints() + " (" + gameData.getTruePoints() + ") points");
		return gameData;
	}

	private AchievementData parseAchievementPoints(final GameData game, final AchievementData ach) {
		final double p = ach.getUnlockPercentage();
		int points;
		if (p <= 100 && p >= 90) {
			points = 1;
		} else if (p < 90 && p >= 75) {
			points = 2;
		} else if (p < 75 && p >= 60) {
			points = 3;
		} else if (p < 60 && p >= 40) {
			points = 4;
		} else if (p < 40 && p >= 20) {
			points = 5;
		} else if (p < 20 && p >= 10) {
			points = 10;
		} else if (p < 10 && p >= 5) {
			points = 20;
		} else if (p < 5 && p >= 3) {
			points = 30;
		} else if (p < 3 && p >= 1) {
			points = 50;
		} else if (p < 1 && p > 0) {
			points = 100;
		} else {
			Log.error("No unlock percentage found for " + game.getTitle() + " (" + game.getId() + ")");
			ach.setPoints(0);
			ach.setRealPoints(0);
			return ach;
		}
		ach.setPoints(points);

		// Retro achievements formula
		// p = points
		// a = achievers
		// t = total users who have played the game
		// r = 0.6
		// RP = p * r + ( p * ( t / a ) * ( 1 - r ) )
		// This formula is the same but replaces t / a by 100/percentage
		double ratio = 0.6;
		int truePoints = (int) Math.round((points * ratio) + points * (100 / p) * (1 - ratio));
		ach.setRealPoints(truePoints);

		return ach;
	}

	@Override
	public ObjectMapper getMapper() {
		return mapper;
	}

	@Override
	protected int getId() {
		return Model.STEAM_CONSOLE_ID;
	}

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.STEAM;
	}

	@Override
	protected Path getLocalDataPath() {
		return steamLocalDataPath;
	}
}

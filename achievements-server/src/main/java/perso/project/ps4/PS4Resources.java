package perso.project.ps4;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import com.fasterxml.jackson.core.JsonProcessingException;

import io.quarkus.logging.Log;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import perso.project.model.GameData;
import perso.project.model.enums.ConsoleSourceEnum;
import perso.project.standalone.AbstractStandaloneResources;

@Path("/ps4")
public class PS4Resources extends AbstractStandaloneResources {
	@Inject
	PS4RequestService ps4RequestService;

	@Inject
	PS4CompareService ps4CompareService;

	@Inject
	@ConfigProperty(name = "ps4.database.path")
	private java.nio.file.Path ps4DatabasePath;

	@GET
	@Path("/console_data")
	@Produces(MediaType.TEXT_PLAIN)
	public String getConsoleIds() throws JsonProcessingException {
		return getConsoleIds(ps4RequestService);
	}

	@GET
	@Path("/game_data")
	@Produces(MediaType.TEXT_PLAIN)
	public String getGameData() throws JsonProcessingException {
		return getGameData(ps4RequestService, ps4DatabasePath);
	}

	@GET
	@Path("/compare_data")
	@Produces(MediaType.TEXT_PLAIN)
	public String getCompareData() throws JsonProcessingException {
		return getCompareData(ps4RequestService, ps4CompareService);
	}

	@GET
	@Path("/existing_data")
	@Produces(MediaType.TEXT_PLAIN)
	public String getExistingData() throws JsonProcessingException {
		return getExistingData(ps4RequestService, ps4DatabasePath);
	}

	@GET
	@Path("/write_database")
	@Produces(MediaType.TEXT_PLAIN)
	public String getWriteDatabase() throws JsonProcessingException {
		return writeDatabase(ps4DatabasePath);
	}

	@GET
	@Path("/full_game_data/{game_id}")
	@Produces(MediaType.TEXT_PLAIN)
	public String getFullGameData(@PathParam("game_id") final int gameId) throws JsonProcessingException {
		final GameData data = ps4RequestService.getFullGameData(gameId);
		Log.info("Returning PS4 data for game " + data.getTitle() + " (" + gameId + ")");
		return ps4RequestService.getMapper().writeValueAsString(data);
	}

	@GET
	@Path("/set_as_beaten/{game_id}")
	public void setGameAsBeaten(@PathParam("game_id") final int gameId) {
		ps4RequestService.setGameAsBeaten(gameId);
	}

	@GET
	@Path("/set_as_mastered/{game_id}")
	public void setGameAsMastered(@PathParam("game_id") final int gameId) {
		ps4RequestService.setGameAsMastered(gameId);
	}

	@GET
	@Path("/remove_from_beaten/{game_id}")
	public void removeGameFromBeaten(@PathParam("game_id") final int gameId) {
		ps4RequestService.removeGameFromBeaten(gameId);
	}

	@GET
	@Path("/remove_from_mastered/{game_id}")
	public void removeGameFromMastered(@PathParam("game_id") final int gameId) {
		ps4RequestService.removeGameFromMastered(gameId);
	}

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.PS4;
	}
}

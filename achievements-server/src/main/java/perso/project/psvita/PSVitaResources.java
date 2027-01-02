package perso.project.psvita;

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

@Path("/psvita")
public class PSVitaResources extends AbstractStandaloneResources {
	@Inject
	PSVitaRequestService psVitaRequestService;

	@Inject
	PSVitaCompareService psVitaCompareService;

	@Inject
	@ConfigProperty(name = "psvita.database.path")
	private java.nio.file.Path psVitaDatabasePath;

	@GET
	@Path("/console_data")
	@Produces(MediaType.TEXT_PLAIN)
	public String getConsoleIds() throws JsonProcessingException {
		return getConsoleIds(psVitaRequestService);
	}

	@GET
	@Path("/game_data")
	@Produces(MediaType.TEXT_PLAIN)
	public String getGameData() throws JsonProcessingException {
		return getGameData(psVitaRequestService, psVitaDatabasePath);
	}

	@GET
	@Path("/compare_data")
	@Produces(MediaType.TEXT_PLAIN)
	public String getCompareData() throws JsonProcessingException {
		return getCompareData(psVitaRequestService, psVitaCompareService);
	}

	@GET
	@Path("/existing_data")
	@Produces(MediaType.TEXT_PLAIN)
	public String getExistingData() throws JsonProcessingException {
		return getExistingData(psVitaRequestService, psVitaDatabasePath);
	}

	@GET
	@Path("/write_database")
	@Produces(MediaType.TEXT_PLAIN)
	public String getWriteDatabase() throws JsonProcessingException {
		return writeDatabase(psVitaDatabasePath);
	}

	@GET
	@Path("/full_game_data/{game_id}")
	@Produces(MediaType.TEXT_PLAIN)
	public String getFullGameData(@PathParam("game_id") final int gameId) throws JsonProcessingException {
		final GameData data = psVitaRequestService.getFullGameData(gameId);
		Log.info("Returning PSVita data for game " + data.getTitle() + " (" + gameId + ")");
		return psVitaRequestService.getMapper().writeValueAsString(data);
	}

	@GET
	@Path("/set_as_beaten/{game_id}")
	public void setGameAsBeaten(@PathParam("game_id") final int gameId) {
		psVitaRequestService.setGameAsBeaten(gameId);
	}

	@GET
	@Path("/set_as_mastered/{game_id}")
	public void setGameAsMastered(@PathParam("game_id") final int gameId) {
		psVitaRequestService.setGameAsMastered(gameId);
	}

	@GET
	@Path("/remove_from_beaten/{game_id}")
	public void removeGameFromBeaten(@PathParam("game_id") final int gameId) {
		psVitaRequestService.removeGameFromBeaten(gameId);
	}

	@GET
	@Path("/remove_from_mastered/{game_id}")
	public void removeGameFromMastered(@PathParam("game_id") final int gameId) {
		psVitaRequestService.removeGameFromMastered(gameId);
	}

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.PSVITA;
	}
}

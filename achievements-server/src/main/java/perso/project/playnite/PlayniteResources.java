package perso.project.playnite;

import com.fasterxml.jackson.core.JsonProcessingException;

import io.quarkus.logging.Log;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;

@Path("/playnite")
public class PlayniteResources {
	@Inject
	PlayniteRequestService playniteRequestService;

	@POST
	@Path("/import")
	@Consumes(MediaType.APPLICATION_JSON)
	public void getImportGames(final String compareData) throws JsonProcessingException {
		Log.info("Received compareData " + compareData);
		playniteRequestService.handleImportGames(compareData);
	}
}

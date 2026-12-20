package perso.project.generic;

import com.fasterxml.jackson.core.JsonProcessingException;

import io.quarkus.logging.Log;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

@Path("/ping")
public class PingResources {
	@GET
	@Path("/ping")
	public void ping() throws JsonProcessingException {
		Log.info("Ping received");
	}
}

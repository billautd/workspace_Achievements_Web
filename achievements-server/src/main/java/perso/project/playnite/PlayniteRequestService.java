package perso.project.playnite;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import io.quarkus.logging.Log;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class PlayniteRequestService {
	private HttpClient httpClient;

	@PostConstruct
	private void postConstruct() {
		httpClient = HttpClient.newHttpClient();
	}

	public void handleImportGames(final String compareDataString) {
		final HttpRequest httpRequest = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:8100/playnite/import")).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(compareDataString)).build();

		try {
			httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
			Log.info("Data sent to Playnite");
		} catch (IOException | InterruptedException e) {
			Log.error("Cannot handle import games data", e);
		}
	}
}

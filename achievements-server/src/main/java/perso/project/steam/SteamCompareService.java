package perso.project.steam;

import jakarta.enterprise.context.ApplicationScoped;
import perso.project.common.AbstractCompareService;
import perso.project.model.Model;
import perso.project.model.enums.ConsoleSourceEnum;

@ApplicationScoped
public class SteamCompareService extends AbstractCompareService {
	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.STEAM;
	}

	@Override
	protected int getConsoleId() {
		return Model.STEAM_CONSOLE_ID;
	}
}

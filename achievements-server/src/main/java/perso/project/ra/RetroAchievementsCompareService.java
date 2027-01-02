package perso.project.ra;

import jakarta.enterprise.context.ApplicationScoped;
import perso.project.common.AbstractCompareService;
import perso.project.model.enums.ConsoleSourceEnum;

@ApplicationScoped
public class RetroAchievementsCompareService extends AbstractCompareService {
	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.RETRO_ACHIEVEMENTS;
	}

	@Override
	protected int getConsoleId() {
		// Unused for multiple console service
		return -1;
	}
}

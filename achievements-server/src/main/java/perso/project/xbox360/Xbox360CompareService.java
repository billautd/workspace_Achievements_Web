package perso.project.xbox360;

import jakarta.enterprise.context.ApplicationScoped;
import perso.project.common.AbstractCompareService;
import perso.project.model.Model;
import perso.project.model.enums.ConsoleSourceEnum;

@ApplicationScoped
public class Xbox360CompareService extends AbstractCompareService {

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.XBOX_360;
	}

	@Override
	protected int getConsoleId() {
		return Model.XBOX360_CONSOLE_ID;
	}
}

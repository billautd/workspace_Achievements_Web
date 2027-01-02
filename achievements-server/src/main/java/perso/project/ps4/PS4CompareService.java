package perso.project.ps4;

import jakarta.enterprise.context.ApplicationScoped;
import perso.project.common.AbstractCompareService;
import perso.project.model.Model;
import perso.project.model.enums.ConsoleSourceEnum;

@ApplicationScoped
public class PS4CompareService extends AbstractCompareService {

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.PS4;
	}

	@Override
	protected int getConsoleId() {
		return Model.PS4_CONSOLE_ID;
	}
}

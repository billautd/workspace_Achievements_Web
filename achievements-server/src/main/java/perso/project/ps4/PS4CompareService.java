package perso.project.ps4;

import jakarta.enterprise.context.ApplicationScoped;
import perso.project.model.Model;
import perso.project.model.enums.ConsoleSourceEnum;
import perso.project.utils.AbstractCompareService;

@ApplicationScoped
public class PS4CompareService extends AbstractCompareService {

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.PS4;
	}

	@Override
	protected int getId() {
		return Model.PS4_CONSOLE_ID;
	}
}

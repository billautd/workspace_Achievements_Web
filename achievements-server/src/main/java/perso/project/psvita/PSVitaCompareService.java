package perso.project.psvita;

import jakarta.enterprise.context.ApplicationScoped;
import perso.project.common.AbstractCompareService;
import perso.project.model.Model;
import perso.project.model.enums.ConsoleSourceEnum;

@ApplicationScoped
public class PSVitaCompareService extends AbstractCompareService {

	@Override
	protected ConsoleSourceEnum getSource() {
		return ConsoleSourceEnum.PSVITA;
	}

	@Override
	protected int getConsoleId() {
		return Model.PSVITA_CONSOLE_ID;
	}
}

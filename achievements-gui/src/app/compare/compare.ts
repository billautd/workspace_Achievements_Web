import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { CompareData, CompareDataStatusEnum } from '../../model/compareData';
import { Model } from '../../model/model';
import { GameDataService } from '../../services/game-data-service';
import { UtilsService } from '../../services/utils-service';
import { CompletionStatusType } from '../../model/gameData';
import { PlayniteService } from '../../services/playnite-service';

@Component({
  selector: 'app-compare',
  imports: [CommonModule],
  templateUrl: './compare.html',
  styleUrl: './compare.scss',
})
export class Compare {
  completionStatusDifferent: CompareData[] = [];
  notInLocal: CompareData[] = [];
  notInDatabase: CompareData[] = [];

  model: Model;
  gameDataService: GameDataService;
  playniteService: PlayniteService;
  isRequestRunning: boolean = false;

  constructor(model: Model,
    gameDataService: GameDataService,
    playniteService: PlayniteService
  ) {
    this.model = model;
    this.gameDataService = gameDataService;
    this.playniteService = playniteService;
  }

  ngOnInit() {
    this.model.getCompareUpdateBehaviorSubject().subscribe(() => {
      this.completionStatusDifferent = [];
      this.notInLocal = [];
      this.notInDatabase = [];

      let okNbr: number = 0;

      for (const compare of this.model.getCompareData()) {
        for (const compareData of compare[1]) {
          const status: CompareDataStatusEnum = compareData.status
          if (status == CompareDataStatusEnum.COMPLETION_STATUS_DIFFERENT) {
            this.completionStatusDifferent.push(compareData);
          } else if (status == CompareDataStatusEnum.NOT_IN_DATABASE) {
            this.notInDatabase.push(compareData);
          } else if (status == CompareDataStatusEnum.NOT_IN_LOCAL) {
            this.notInLocal.push(compareData);
          } else if (status == CompareDataStatusEnum.OK) {
            okNbr++;
          }
        }
      }

      this.completionStatusDifferent.sort((a, b) => a.name.localeCompare(b.name));
      this.notInLocal.sort((a, b) => a.name.localeCompare(b.name));
      this.notInDatabase.sort((a, b) => a.name.localeCompare(b.name));
    })
  }

  async copyToClipboard(text: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(text);
    } catch (err) {
      console.error('Failed to copy text: ', err);
    }
  }

  importAllGames(): void {
    console.log("Importing games to Playnite")
    let compareData: CompareData[] = [];
    this.model.getCompareData().forEach((v, k) => {
      let notInLocalCompareData: CompareData[] = v.filter(data => data.status == CompareDataStatusEnum.NOT_IN_LOCAL);
      notInLocalCompareData.forEach(d => compareData.push(d));
    });
    this.playniteService.importGames(compareData);
  }

  compare(): void {
    this.isRequestRunning = true;
    this.gameDataService.requestCompareData(this.model).then(() => {
      console.log("Compare data OK");
      this.isRequestRunning = false;
    })
  }

  completionStatusClass(status: CompletionStatusType): any {
    return UtilsService.completionStatusClass(status);
  }

  completionStatusText(status: CompletionStatusType): string {
    return UtilsService.completionStatusText(status);
  }

  completionStatusIcon(status: CompletionStatusType): string {
    return UtilsService.completionStatusIcon(status);
  }

  consoleIcon(name: string): string {
    return UtilsService.consoleIcon(name);
  }

}

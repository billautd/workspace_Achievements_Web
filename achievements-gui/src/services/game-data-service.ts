import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { BehaviorSubject, Observable, of } from 'rxjs';
import { ConsoleData, ConsoleSource } from '../model/consoleData';
import { GameData } from '../model/gameData';
import { Model } from '../model/model';
import { PS3GameDataService } from './ps3-game-data-service';
import { PSVitaGameDataService } from './psvita-game-data-service';
import { RAGameDataService } from './ra-game-data-service';
import { SteamGameDataService } from './steam-game-data-service';
import { Xbox360GameDataService } from './xbox360-game-data-service';
import { AbstractSpecificGameDataService } from './abstract-game-data-service';
import { PS4GameDataService } from './ps4-game-data-service';

@Injectable({
  providedIn: 'root',
})
export class GameDataService {
  http: HttpClient = inject(HttpClient);
  raDataService: RAGameDataService;
  steamDataService: SteamGameDataService;
  ps3DataService: PS3GameDataService;
  psVitaDataService: PSVitaGameDataService;
  xbox360DataService: Xbox360GameDataService;
  ps4DataService: PS4GameDataService;

  sourcesToRequest: ConsoleSource[] = [
    ConsoleSource.PS3,
    ConsoleSource.PSVITA,
    ConsoleSource.XBOX_360,
    ConsoleSource.RETRO_ACHIEVEMENTS,
    ConsoleSource.STEAM
    //,ConsoleSource.PS4
  ];

  constructor(raDataService: RAGameDataService,
    steamDataService: SteamGameDataService,
    ps3DataService: PS3GameDataService,
    psVitaDataService: PSVitaGameDataService,
    xbox360DataService: Xbox360GameDataService,
    ps4DataService: PS4GameDataService
  ) {
    this.raDataService = raDataService;
    this.steamDataService = steamDataService;
    this.ps3DataService = ps3DataService;
    this.psVitaDataService = psVitaDataService;
    this.xbox360DataService = xbox360DataService;
    this.ps4DataService = ps4DataService;
  }

  /**
 * Add data to model
 * @param data Data received from games_socket
 */
  readData(data: GameData[], modelSubject: BehaviorSubject<GameData[]>): Observable<GameData[]> {
    modelSubject.next(data);
    console.log("Read " + data.length + " data")
    return of(modelSubject.getValue());
  }

  async requestConsoleData(model: Model): Promise<any> {
    const processing = (consoleData: ConsoleData[]) => {
      for (const cons of consoleData) {
        //Init map
        cons.Games = new Map();
        //Add console data to model map
        model.getConsoleData().set(cons.ID, cons);
      }
    }

    console.log("Requesting console data for sources : " + this.sourcesToRequest);

    //All requests are executed simultaneously but method returns when all are done
    return Promise.all(
      Object.values(ConsoleSource).map(source =>
        this.sourcesToRequest.includes(source) ? this.getService(source)?.requestConsoleData(this.http) ??
          Promise.resolve<ConsoleData[]>([]) : Promise.resolve<ConsoleData[]>([])
      )).then((allRes) => {
        allRes.forEach(processing);
      })
  }

  async requestAllGameData(model: Model): Promise<any> {
    console.log("Requesting game data for sources : " + this.sourcesToRequest);

    return Promise.all(
      Object.values(ConsoleSource).map(source =>
        this.sourcesToRequest.includes(source) ? this.getService(source)?.requestAllGameData(model, this.http) ??
          Promise.resolve<ConsoleData[]>([]) : Promise.resolve<ConsoleData[]>([])
      )).then(() => { });
  }

  async requestExistingData(model: Model): Promise<any> {
    console.log("Requesting existing game data for sources : " + this.sourcesToRequest);

    return Promise.all(
      Object.values(ConsoleSource).map(source =>
        this.sourcesToRequest.includes(source) ? this.getService(source)?.requestExistingGameData(model, this.http) ??
          Promise.resolve<ConsoleData[]>([]) : Promise.resolve<ConsoleData[]>([])
      )).then(() => { });
  }

  async requestCompareData(model: Model): Promise<any> {
    console.log("Requesting compare game data for sources : " + this.sourcesToRequest);

    return Promise.all(
      Object.values(ConsoleSource).map(source =>
        this.sourcesToRequest.includes(source) ? this.getService(source)?.compareData(model, this.http) ??
          Promise.resolve<ConsoleData[]>([]) : Promise.resolve<ConsoleData[]>([])
      )).then(() => { });
  }

  async requestGameData(data: GameData, model: Model): Promise<any> {
    console.log("Requesting individual game data for : " + data.Title);

    let consoleId: number = data.ConsoleID;
    let consoleData: ConsoleData | undefined = model.getConsoleData().get(consoleId);
    if (!consoleData) {
      console.log("No console data found for game " + data.Title)
      return;
    }
    return this.getService(consoleData.Source)?.requestFullGameData(consoleId, data.ID, model, this.http)
  }

  async setGameAsBeaten(data: GameData, model: Model): Promise<any> {
    console.log("Setting game " + data.Title + " as Beaten");

    let consoleId: number = data.ConsoleID;
    let consoleData: ConsoleData | undefined = model.getConsoleData().get(consoleId);
    if (!consoleData) {
      console.log("No console data found for game " + data.Title)
      return;
    }
    return this.getService(consoleData.Source)?.setGameAsBeaten(consoleId, data.ID, model, this.http)
  }

  async setGameAsMastered(data: GameData, model: Model): Promise<any> {
    console.log("Setting game " + data.Title + " as Mastered");

    let consoleId: number = data.ConsoleID;
    let consoleData: ConsoleData | undefined = model.getConsoleData().get(consoleId);
    if (!consoleData) {
      console.log("No console data found for game " + data.Title)
      return;
    }
    return this.getService(consoleData.Source)?.setGameAsMastered(consoleId, data.ID, model, this.http)
  }

  async removeGameFromBeaten(data: GameData, model: Model): Promise<any> {
    console.log("Removing game " + data.Title + " from Beaten");

    let consoleId: number = data.ConsoleID;
    let consoleData: ConsoleData | undefined = model.getConsoleData().get(consoleId);
    if (!consoleData) {
      console.log("No console data found for game " + data.Title)
      return;
    }
    return this.getService(consoleData.Source)?.removeGameFromBeaten(consoleId, data.ID, model, this.http)
  }

  async removeGameFromMastered(data: GameData, model: Model): Promise<any> {
    console.log("Removing game " + data.Title + " from Mastered");

    let consoleId: number = data.ConsoleID;
    let consoleData: ConsoleData | undefined = model.getConsoleData().get(consoleId);
    if (!consoleData) {
      console.log("No console data found for game " + data.Title)
      return;
    }
    return this.getService(consoleData.Source)?.removeGameFromMastered(consoleId, data.ID, model, this.http)
  }

  getService(source: ConsoleSource): AbstractSpecificGameDataService | null {
    switch (source) {
      case ConsoleSource.PS3:
        return this.ps3DataService;
      case ConsoleSource.PSVITA:
        return this.psVitaDataService;
      case ConsoleSource.RETRO_ACHIEVEMENTS:
        return this.raDataService;
      case ConsoleSource.STEAM:
        return this.steamDataService;
      case ConsoleSource.XBOX_360:
        return this.xbox360DataService;
      case ConsoleSource.PS4:
        return this.ps4DataService;
      default:
        console.log("No service for source " + source);
        return null;
    }
  }
}

import { HttpClient } from "@angular/common/http";
import { inject, Injectable } from "@angular/core";
import { firstValueFrom } from "rxjs";
import { GameData } from "../model/gameData";
import { environment } from "../environments/environment";
import { CompareData } from "../model/compareData";


@Injectable({
  providedIn: 'root',
})
export class PlayniteService {
  http: HttpClient = inject(HttpClient);

  PLAYNITE_PATH: string = "playnite/";
  IMPORT_GAMES = "import/"

  constructor() {
  }

  importGames(compareData: CompareData[]): void {
    const data: string = JSON.stringify(compareData);
    console.log("Importing games to Playnite " + data);
    this.http.post(environment.API_URL + this.getMainPath() + this.IMPORT_GAMES, data, {
      headers: {
        'Content-Type': 'application/json'
      }
    }).subscribe();
  }

  getMainPath(): string {
    return this.PLAYNITE_PATH;
  }
}

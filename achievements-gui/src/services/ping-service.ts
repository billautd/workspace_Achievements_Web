import { HttpClient } from "@angular/common/http";
import { inject, Injectable } from "@angular/core";
import { firstValueFrom } from "rxjs";
import { GameData } from "../model/gameData";
import { environment } from "../environments/environment";
import { CompareData } from "../model/compareData";


@Injectable({
  providedIn: 'root',
})
export class PingService {
  http: HttpClient = inject(HttpClient);

  PING_PATH: string = "ping/";
  PING = "ping/"

  constructor() {
  }

  async ping(): Promise<any> {
    console.log("Ping server");
    await firstValueFrom(this.http.get<any>(environment.API_URL + this.getMainPath() + this.PING));
  }

  getMainPath(): string {
    return this.PING_PATH;
  }
}

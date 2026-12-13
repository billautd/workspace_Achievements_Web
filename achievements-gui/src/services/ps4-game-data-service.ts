import { Injectable } from '@angular/core';
import { ConsoleSource } from '../model/consoleData';
import { PS4_CONSOLE_ID } from '../model/model';
import { AbstractStandaloneDataService } from './abstract-standalone-game-data-service';

@Injectable({
  providedIn: 'root'
})
export class PS4GameDataService extends AbstractStandaloneDataService {
  PS4_PATH: string = "ps4/";

  override getId(): number {
    return PS4_CONSOLE_ID;
  }
  override getSource(): ConsoleSource {
    return ConsoleSource.PS4;
  }
  override getMainPath(): string {
    return this.PS4_PATH;
  }
}

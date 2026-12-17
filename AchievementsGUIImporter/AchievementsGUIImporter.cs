using Newtonsoft.Json;
using System;
using System.Collections.Generic;
using System.IO;
using System.Net;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Controls;
using Playnite.SDK;
using Playnite.SDK.Events;
using Playnite.SDK.Plugins;
using System.Runtime.Serialization.Json;
using Playnite.SDK.Models;
using System.Linq;
using System.Text;

namespace AchievementsGUIImporter
{
    public class AchievementsGUIImporter : GenericPlugin
    {
        private static readonly ILogger logger = LogManager.GetLogger();
        private HttpListener httpListener;
        private CancellationTokenSource cancellation;

        private AchievementsGUIImporterSettingsViewModel settings { get; set; }

        public override Guid Id { get; } = Guid.Parse("4b56bd13-843b-46ad-a07f-d1a1bb585a66");

        public AchievementsGUIImporter(IPlayniteAPI api) : base(api)
        {
            settings = new AchievementsGUIImporterSettingsViewModel(this);
            Properties = new GenericPluginProperties
            {
                HasSettings = true
            };
        }

        public override void OnGameInstalled(OnGameInstalledEventArgs args)
        {
            // Add code to be executed when game is finished installing.
        }

        public override void OnGameStarted(OnGameStartedEventArgs args)
        {
            // Add code to be executed when game is started running.
        }

        public override void OnGameStarting(OnGameStartingEventArgs args)
        {
            // Add code to be executed when game is preparing to be started.
        }

        public override void OnGameStopped(OnGameStoppedEventArgs args)
        {
            // Add code to be executed when game is preparing to be started.
        }

        public override void OnGameUninstalled(OnGameUninstalledEventArgs args)
        {
            // Add code to be executed when game is uninstalled.
        }

        public override void OnApplicationStarted(OnApplicationStartedEventArgs args)
        {
            StartHttpServer();
        }

        public override void OnApplicationStopped(OnApplicationStoppedEventArgs args)
        {
            StopHttpServer();
        }

        public override void OnLibraryUpdated(OnLibraryUpdatedEventArgs args)
        {
            // Add code to be executed when library is updated.
        }

        public override ISettings GetSettings(bool firstRunSettings)
        {
            return settings;
        }

        public override UserControl GetSettingsView(bool firstRunSettings)
        {
            return new AchievementsGUIImporterSettingsView();
        }

        private void StartHttpServer()
        {
            logger.Info("AchievementsGUI Importer HTTP server started at port 8100");
            cancellation = new CancellationTokenSource();

            httpListener = new HttpListener();
            httpListener.Prefixes.Add("http://localhost:8100/");

            httpListener.Start();

            Task.Run(() => ListenAsync(cancellation.Token));
        }

        private void StopHttpServer()
        {
            cancellation.Cancel();

            if (httpListener != null)
            {
                httpListener.Stop();
                httpListener.Close();
                httpListener = null;
            }

            logger.Info("AchievementsGUI Importer HTTP server stopped");
        }

        private async Task ListenAsync(CancellationToken token)
        {
            while (!token.IsCancellationRequested)
            {
                HttpListenerContext context = await httpListener.GetContextAsync();
                _ = Task.Run(() => HandleRequestAsync(context));
            }
        }

        private async Task HandleRequestAsync(HttpListenerContext context)
        {
            if (context.Request.HttpMethod == "POST" && context.Request.Url.AbsolutePath == "/playnite/import")
            {
                using (StreamReader reader = new StreamReader(context.Request.InputStream, Encoding.UTF8))
                {
                    string body = await reader.ReadToEndAsync();
                    logger.Info("Received message " + body);
                    List<AchievementsGUIData> data = JsonConvert.DeserializeObject<List<AchievementsGUIData>>(body);
                    logger.Info("Found " + data.Count + " objects");
                    data.ForEach(d =>
                    {
                        try
                        {
                            Game game = new Game(d.name);
                            logger.Info(game.Name + " -> ");

                            string playniteSource = GetPlayniteSource(d.source);
                            if (playniteSource == "Steam")
                            {
                                logger.Info("Steam source : Ignored");
                                return;
                            }
                            GameSource source = PlayniteApi.Database.Sources.ToList().Find(s => s.Name == GetPlayniteSource(d.source));
                            logger.Info("Source : " + source);
                            game.SourceId = source.Id;

                            Platform platform = PlayniteApi.Database.Platforms.ToList().Find(p => p.Name == d.consoleName);
                            logger.Info("Platform : " + platform);
                            game.PlatformIds = new List<Guid>() { platform.Id };

                            CompletionStatus completionStatus = PlayniteApi.Database.CompletionStatuses.ToList().Find(cs => cs.Name.Contains("Not Played"));
                            logger.Info("Completion status : " + completionStatus);
                            game.CompletionStatusId = completionStatus.Id;

                            PlayniteApi.Database.Games.Add(game);
                            logger.Info("Added " + d.name);
                        }
                        catch (Exception e)
                        {
                            logger.Error(e, "Failed to add game");
                        }
                    });
                }
            }
        }

        private string GetPlayniteSource(string gameSource)
        {
            switch (gameSource)
            {
                case "STEAM": return "Steam";
                case "RETRO_ACHIEVEMENTS": return "RetroAchievements";
                default: return "Standalone";
            }
        }
    }
}
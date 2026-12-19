import type { CapacitorConfig } from "@capacitor/cli";

const config: CapacitorConfig = {
  appId: "in.saathi.app",
  appName: "Saathi",
  webDir: "dist",
  server: {
    // The app talks to the Saathi server over plain http on the local network during development.
    androidScheme: "http",
    cleartext: true,
  },
  plugins: {
    LocalNotifications: {
      smallIcon: "ic_stat_icon_config_sample",
      iconColor: "#39E58C",
    },
  },
};

export default config;

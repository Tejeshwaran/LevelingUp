// What an update check found. Shared by the main process (which checks) and the screens (which show the banners).

export interface ContentUpdate {
  version: number
  count: number
}

export interface AppUpdate {
  version: string
  changelog: string
  url: string
  /** This app is older than the server's minimum: update soon. */
  required: boolean
}

export interface UpdateInfo {
  content: ContentUpdate | null
  app: AppUpdate | null
  checkedAt: number | null
}

export function isWeCom(): boolean {
  return /wxwork/i.test(navigator.userAgent)
}

export function weComAuthorizeUrl(redirect: string): string {
  return `/api/public/wecom/authorize?redirect=${encodeURIComponent(redirect)}`
}

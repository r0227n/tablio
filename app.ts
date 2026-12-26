export interface DraftValidation {
  ok: boolean;
  code: string;
  name: string;
  url: string;
}

function hasValidHost(authority: string): boolean {
  if (!authority || authority.includes("@") || authority.includes(" ")) {
    return false;
  }
  const colonIdx = authority.indexOf(":");
  const host = (colonIdx >= 0 ? authority.slice(0, colonIdx) : authority).toLowerCase();
  if (!host) {
    return false;
  }
  if (host === "localhost") {
    return true;
  }
  if (host.startsWith(".") || host.endsWith(".") || host.includes("..")) {
    return false;
  }
  return host.includes(".");
}

export function validateSiteDraft(
  rawName: string,
  rawUrl: string
): DraftValidation {
  const name = rawName.trim().slice(0, 24);
  if (name === "") {
    return { ok: false, code: "E_EMPTY_NAME", name: "", url: "" };
  }

  const trimmedUrl = rawUrl.trim();
  if (trimmedUrl === "") {
    return { ok: false, code: "E_EMPTY_URL", name, url: "" };
  }

  for (let i = 0; i < trimmedUrl.length; i++) {
    const code = trimmedUrl.charCodeAt(i);
    if (code <= 0x20 || code === 0x7f) {
      return { ok: false, code: "E_INVALID_URL", name, url: "" };
    }
  }

  const lower = trimmedUrl.toLowerCase();
  let candidate = trimmedUrl;
  const schemeSep = lower.indexOf(":");
  const slashIdx = lower.indexOf("/");
  const hasExplicitScheme = schemeSep > 0 && (slashIdx === -1 || schemeSep < slashIdx);

  if (hasExplicitScheme) {
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
      return { ok: false, code: "E_UNSAFE_SCHEME", name, url: "" };
    }
  } else {
    candidate = "https://" + trimmedUrl;
  }

  const afterScheme = candidate.startsWith("https://")
    ? candidate.slice(8)
    : candidate.slice(7);
  const pathPos = afterScheme.indexOf("/");
  const queryPos = afterScheme.indexOf("?");
  const hashPos = afterScheme.indexOf("#");

  let authorityEnd = afterScheme.length;
  if (pathPos >= 0 && pathPos < authorityEnd) authorityEnd = pathPos;
  if (queryPos >= 0 && queryPos < authorityEnd) authorityEnd = queryPos;
  if (hashPos >= 0 && hashPos < authorityEnd) authorityEnd = hashPos;

  const authority = afterScheme.slice(0, authorityEnd);
  if (!hasValidHost(authority)) {
    return { ok: false, code: "E_INVALID_HOST", name, url: "" };
  }

  const normalizedUrl =
    authorityEnd === afterScheme.length ? candidate + "/" : candidate;

  return { ok: true, code: "", name, url: normalizedUrl };
}

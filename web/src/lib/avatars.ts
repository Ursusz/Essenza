/**
 * How each avatar of the API (table `avatar`, unlocked by level) is drawn: an emoji on a gradient.
 * A code missing here falls back to the initials, so the API can add avatars before the web app.
 */
export interface AvatarArt {
  emoji: string;
  from: string;
  to: string;
}

export const AVATAR_ART: Record<string, AvatarArt> = {
  LAVENDER: { emoji: '🪻', from: '#c3b1e1', to: '#8e7cc3' },
  CITRUS: { emoji: '🍋', from: '#fff176', to: '#ffb74d' },
  MINT: { emoji: '🌿', from: '#b2f2bb', to: '#38b28c' },
  ROSE: { emoji: '🌹', from: '#ffb3c1', to: '#e0457b' },
  BLOSSOM: { emoji: '🌸', from: '#ffe1ec', to: '#f48fb1' },
  COFFEE: { emoji: '☕', from: '#d7b899', to: '#8d5b3a' },
  SANDALWOOD: { emoji: '🪵', from: '#f3d9b1', to: '#b07d4f' },
  OCEAN: { emoji: '🌊', from: '#a1e3f9', to: '#2b7bd6' },
  NIGHT: { emoji: '🌙', from: '#5b5fc7', to: '#1f1b4d' },
  CRYSTAL: { emoji: '🔮', from: '#e0c3fc', to: '#8ec5fc' },
  BUTTERFLY: { emoji: '🦋', from: '#b3e5fc', to: '#7e57c2' },
  DIAMOND: { emoji: '💎', from: '#d4fcff', to: '#5aa9e6' },
  STAR: { emoji: '🌟', from: '#fff3b0', to: '#ff9f43' },
  CROWN: { emoji: '👑', from: '#ffe082', to: '#e09a00' },
};

export function avatarArt(code?: string | null): AvatarArt | null {
  return (code && AVATAR_ART[code]) || null;
}

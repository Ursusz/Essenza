import { api, json } from './client';
import type { Article, ArticleCard, ArticleInput, ArticleKind, Season } from './types';

export function getArticles(kind?: ArticleKind, season?: Season): Promise<ArticleCard[]> {
  const params = new URLSearchParams();
  if (kind) params.set('kind', kind);
  if (season) params.set('season', season);
  const query = params.toString();
  return api<ArticleCard[]>(`/articles${query ? `?${query}` : ''}`);
}

export function getArticle(id: number | string): Promise<Article> {
  return api<Article>(`/articles/${encodeURIComponent(String(id))}`);
}

/** 403 NOT_INFLUENCER without the role, 429 after 3 articles in a day. */
export function publishArticle(input: ArticleInput): Promise<Article> {
  return api<Article>('/articles', json('POST', input));
}

export function updateArticle(id: number, input: ArticleInput): Promise<Article> {
  return api<Article>(`/articles/${id}`, json('PUT', input));
}

export function deleteArticle(id: number): Promise<void> {
  return api<void>(`/articles/${id}`, { method: 'DELETE' });
}

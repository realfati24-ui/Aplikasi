export const LISTS = {
  trending: { title: 'Sedang Tren', icon: 'flame', args: 'sort:TRENDING_DESC' },
  airing: { title: 'Sedang Tayang', icon: 'tv', args: 'status:RELEASING,sort:POPULARITY_DESC' },
  season: { title: 'Musim Ini', icon: 'sparkles', args: 'season:$s,seasonYear:$y,sort:POPULARITY_DESC' },
  top: { title: 'Rating Tertinggi', icon: 'trophy', args: 'sort:SCORE_DESC' },
  upcoming: { title: 'Segera Tayang', icon: 'clock', args: 'status:NOT_YET_RELEASED,sort:POPULARITY_DESC' },
  movie: { title: 'Film Anime', icon: 'film', args: 'format:MOVIE,sort:POPULARITY_DESC' },
};

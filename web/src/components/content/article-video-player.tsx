"use client";

import { useState } from "react";
import type { ArticleVideo } from "@/content/types";

export function ArticleVideoPlayer({ video }: { video: ArticleVideo }) {
  const [loaded, setLoaded] = useState(false);
  const id = encodeURIComponent(video.youtubeId);

  return (
    <figure className="reading-video">
      {loaded ? (
        <iframe
          title={video.title}
          src={`https://www.youtube-nocookie.com/embed/${id}`}
          ref={(frame) => { frame?.focus(); }}
          referrerPolicy="strict-origin-when-cross-origin"
          allow="encrypted-media; picture-in-picture"
          allowFullScreen
        />
      ) : (
        <button className="primary-control" type="button" onClick={() => setLoaded(true)}>
          Load video from YouTube
        </button>
      )}
      <figcaption>
        <a href={`https://www.youtube.com/watch?v=${id}`}>Watch {video.title} on YouTube</a>
      </figcaption>
    </figure>
  );
}

-- Agriculture news: headlines with a link to the page of the publisher.
--
-- Adds four tables and fills in the sources. Changes no existing table or value. Can be run again; it then keeps which
-- sources are switched on.
-- Run before starting a backend with the news module (ddl-auto is "validate").
--
-- Only headline, publisher, time and link are stored, never the text or photos of an article.
-- "terms" says what the publisher allows. Several allow only non-commercial use: switch those off before Agrivo earns
-- money, or ask them first. Their news disappears from the app at once:
--   UPDATE news_sources SET enabled = false WHERE terms LIKE 'Non-commercial%';
--
-- Undo (saved news are lost): DROP TABLE news_saved, news_article_crops, news_articles, news_sources;
BEGIN;

CREATE TABLE IF NOT EXISTS news_sources (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name         varchar(80)  NOT NULL,              -- shown as the publisher
    url          varchar(600) NOT NULL UNIQUE,
    language     varchar(2)   NOT NULL,              -- en, te or hi
    farming_only boolean      NOT NULL DEFAULT false, -- everything in it is about farming, so nothing is left out
    enabled      boolean      NOT NULL DEFAULT true,
    terms        varchar(300)
);

CREATE TABLE IF NOT EXISTS news_articles (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    source_id    uuid          NOT NULL REFERENCES news_sources (id) ON DELETE CASCADE,
    publisher    varchar(80)   NOT NULL,
    language     varchar(2)    NOT NULL,
    title        varchar(300)  NOT NULL,
    url          varchar(1000) NOT NULL UNIQUE,
    topic        varchar(20)   NOT NULL,
    published_at timestamptz   NOT NULL              -- when we first saw it, if the source does not say
);

CREATE INDEX IF NOT EXISTS idx_news_articles_latest ON news_articles (published_at DESC, id);
CREATE INDEX IF NOT EXISTS idx_news_articles_source ON news_articles (source_id);

-- "crop" is the name before the "=" in resources/news/words.txt
CREATE TABLE IF NOT EXISTS news_article_crops (
    article_id uuid        NOT NULL REFERENCES news_articles (id) ON DELETE CASCADE,
    crop       varchar(50) NOT NULL,
    PRIMARY KEY (article_id, crop)
);

CREATE TABLE IF NOT EXISTS news_saved (
    user_id    uuid        NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    article_id uuid        NOT NULL REFERENCES news_articles (id) ON DELETE CASCADE,
    saved_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, article_id)
);

CREATE INDEX IF NOT EXISTS idx_news_saved_article ON news_saved (article_id);

INSERT INTO news_sources (name, url, language, farming_only, terms) VALUES
('PIB', 'https://www.pib.gov.in/RssMain.aspx?ModId=6&Lang=1&reg=3', 'en', false,
 'Free to use when the source is named'),
('PIB', 'https://www.pib.gov.in/RssMain.aspx?ModId=6&Lang=2&reg=3', 'hi', false,
 'Free to use when the source is named'),
('BusinessLine', 'https://www.thehindubusinessline.com/economy/agri-business/feeder/default.rss', 'en', true,
 'Non-commercial use only, with credit'),
('The Hindu', 'https://www.thehindu.com/sci-tech/agriculture/feeder/default.rss', 'en', true,
 'Non-commercial use only, with credit'),
('Economic Times', 'https://economictimes.indiatimes.com/news/economy/agriculture/rssfeeds/1202099874.cms', 'en',
 true, 'Non-commercial use assumed, terms not confirmed'),
('Rural Voice', 'https://eng.ruralvoice.in/rss/latest-posts', 'en', false,
 'Non-commercial use assumed: the site forbids copying its material'),
('Rural Voice', 'https://www.ruralvoice.in/rss/latest-posts', 'hi', false,
 'Non-commercial use assumed: the site forbids copying its material'),
('Kisan Tak', 'https://www.kisantak.in/rssfeeds?id=home', 'hi', false,
 'Non-commercial use only, personal'),
('Gaon Connection', 'https://gaonconnection.com/feed/', 'hi', false,
 'Non-commercial use assumed, terms not confirmed'),
('NT News', 'https://www.ntnews.com/agriculture/feed', 'te', false,
 'Non-commercial use assumed, terms not confirmed'),
('NT News', 'https://www.ntnews.com/tag/farmers/feed', 'te', false,
 'Non-commercial use assumed, terms not confirmed'),
('NT News', 'https://www.ntnews.com/tag/agriculture/feed', 'te', false,
 'Non-commercial use assumed, terms not confirmed'),
('Rythu Nestham', 'https://rythunestham.in/feed/', 'te', true,
 'Non-commercial use assumed, terms not confirmed'),
('Eruvaaka', 'https://eruvaaka.com/feed/', 'te', true,
 'Non-commercial use assumed, terms not confirmed'),
('ABP Desam', 'https://telugu.abplive.com/agriculture/feed', 'te', false,
 'Non-commercial use assumed, terms not confirmed'),
('News18 Telugu', 'https://telugu.news18.com/commonfeeds/v1/tel/rss/agriculture.xml', 'te', false,
 'Non-commercial use assumed, terms not confirmed'),
('Vaartha', 'https://vaartha.com/feed/', 'te', false,
 'Non-commercial use assumed, terms not confirmed')
ON CONFLICT (url) DO NOTHING;

COMMIT;

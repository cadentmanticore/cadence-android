import { integer, pgTable, text } from "drizzle-orm/pg-core";

export const releaseDownloads = pgTable("release_downloads", {
  version: text("version").primaryKey(),
  count: integer("count").notNull().default(0),
});

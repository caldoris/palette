import type {VercelRequest, VercelResponse} from "@vercel/node";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  if (req.method !== "GET") {
    res.status(405).send("method not allowed");
    return;
  }
  const key = process.env.CURSEFORGE_API_KEY;
  if (!key) {
    res.status(500).send("not configured");
    return;
  }
  const mod = String(req.query.mod || "");
  const file = String(req.query.file || "");
  if (!/^\d+$/.test(mod) || !/^\d+$/.test(file)) {
    res.status(400).send("bad request");
    return;
  }
  const upstream = await fetch(`https://api.curseforge.com/v1/mods/${mod}/files/${file}/download-url`, {
    headers: {"x-api-key": key, "Accept": "application/json"},
  });
  res
    .status(upstream.status)
    .setHeader("Content-Type", "application/json")
    .setHeader("Cache-Control", "public, s-maxage=300")
    .send(await upstream.text());
}

import type {VercelRequest, VercelResponse} from "@vercel/node";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  if (req.method !== "POST") {
    res.status(405).send("method not allowed");
    return;
  }
  const key = process.env.CURSEFORGE_API_KEY;
  if (!key) {
    res.status(500).send("not configured");
    return;
  }
  const list = req.body && req.body.fingerprints;
  if (!Array.isArray(list) || list.length === 0 || list.length > 300 || !list.every((n) => Number.isInteger(n))) {
    res.status(400).send("bad request");
    return;
  }
  const upstream = await fetch("https://api.curseforge.com/v1/fingerprints/432", {
    method: "POST",
    headers: {"x-api-key": key, "Accept": "application/json", "Content-Type": "application/json"},
    body: JSON.stringify({fingerprints: list}),
  });
  res.status(upstream.status).setHeader("Content-Type", "application/json").send(await upstream.text());
}

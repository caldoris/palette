import type {VercelRequest, VercelResponse} from "@vercel/node";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  const key = process.env.CURSEFORGE_API_KEY;
  if (!key) {
    res.status(500).json({ok: false, problem: "key missing in Vercel"});
    return;
  }
  const upstream = await fetch("https://api.curseforge.com/v1/games/432", {
    headers: {"x-api-key": key, "Accept": "application/json"},
  });
  res.status(200).json({ok: upstream.status === 200, curseforgeStatus: upstream.status});
}

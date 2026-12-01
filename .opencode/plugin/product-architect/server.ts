// product-architect — opencode v2 plugin bootstrap. Written by
// delta-workspace.py; carries NO logic of its own. Finds the skill wherever
// this machine installed it and delegates `setup()` to the real plugin
// there (product-architect/harness/opencode/product-architect.ts). Silent
// (returns no hooks) when the skill is not installed. Same idea as the
// Claude Code hook commands in .claude/settings.json.
//
// v2's default-export contract (live-probed 2026-09-26): `export default
// { id, setup }`, not 1.x's named `export const X: Plugin = ...` — see the
// real plugin file's header comment for what changed and the full hook
// vocabulary now confirmed against opencode's own source.
//
// Named `server.ts`, NOT `product-architect.ts`: for a local directory
// plugin target, opencode v2's Host.resolve() (packages/plugin/src/host.ts)
// looks for a file literally named `server.*` or `index.*` inside the
// directory — it does not consult `package.json`'s "main" field the way a
// bare Node/Bun directory import would. See the module-level comment above
// OPENCODE_BOOTSTRAP_PACKAGE_JSON for the live-probe that found this.
import { existsSync } from "fs";
import path from "path";

const HOME = process.env.HOME || "";
const ROOTS = [
  process.env.PA_SKILL_DIR ? path.join(process.env.PA_SKILL_DIR, "..") : "",
  path.join(HOME, ".claude", "skills"),
  path.join(HOME, ".agents", "skills"),
  path.join(HOME, ".config", "opencode", "skill"),
  path.join(HOME, ".config", "opencode", "skills"),
  path.join(HOME, ".codex", "skills"),
  ".claude/skills",
  ".opencode/skill",
  ".agents/skills"
].filter(Boolean);

export default {
  id: "product-architect",
  setup: async (ctx) => {
    const directory = (ctx && ctx.location && ctx.location.directory) || process.cwd();
    for (const r of ROOTS) {
      const f = path.resolve(directory, r, "product-architect", "harness", "opencode", "product-architect.ts");
      if (existsSync(f)) {
        const mod = await import(f);
        const real = mod.default;
        if (real && typeof real.setup === "function") return real.setup(ctx);
      }
    }
    return {};
  }
};

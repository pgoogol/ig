// Zapisane rolki z eksportu Instagrama. Czyta go przeglądarka: archiwum waży setki megabajtów i
// są w nim rozmowy, a serwer potrzebuje samych linków.

import { unzip } from 'unzipit'

import { validationMessages } from '@/shared/validationMessages'
import { z } from '@/shared/zod'

export interface ExportedReel {
  url: string
  /** Rolka bywa w kilku kolekcjach naraz, a bez żadnej ma tu samo `NO_COLLECTION`. */
  collections: string[]
}

export interface InstagramExport {
  /** Od ostatnio zapisanej. */
  reels: ExportedReel[]
  /** Ile zapisanych postów nie jest rolkami. */
  otherPosts: number
}

export const NO_COLLECTION = ''

/**
 * Etykiety pól są w języku konta, więc liczy się tylko budowa: spośród wszystkich pól `href` ma
 * jedynie link do posta, a kolekcja zaczyna się od swojej nazwy.
 */
const nodeSchema = z.object({
  value: z.string().optional(),
  href: z.string().optional(),
  get dict() {
    return z.array(nodeSchema).optional()
  },
})
const listSchema = z.array(z.object({ label_values: z.array(nodeSchema).nonempty() }))

type ExportNode = z.infer<typeof nodeSchema>

export async function readInstagramExport(archive: Blob): Promise<InstagramExport> {
  try {
    const { entries } = await unzip(archive)
    const readList = async (name: string) => {
      const file = Object.values(entries).find((entry) => entry.name.endsWith(name))
      return listSchema.parse(await file?.json())
    }
    const posts = await readList('/saved_posts.json')
    const collections = await readList('/saved_collections.json')
    return combine(
      posts.flatMap((post) => findLinks(post.label_values)),
      collections.map(({ label_values: fields }) => ({
        name: joinBytes(fields[0].value ?? NO_COLLECTION),
        links: new Set(findLinks(fields)),
      })),
    )
  } catch (cause) {
    throw new Error(validationMessages.unreadableExport, { cause })
  }
}

function combine(
  links: string[],
  collections: { name: string; links: Set<string> }[],
): InstagramExport {
  const reels = links
    .filter((link) => /\/(reel|tv)\//.test(link))
    .map((url) => {
      const names = collections.filter((it) => it.links.has(url)).map((it) => it.name)
      return { url, collections: names.length > 0 ? names : [NO_COLLECTION] }
    })
  return { reels, otherPosts: links.length - reels.length }
}

function findLinks(nodes: ExportNode[]): string[] {
  return nodes.flatMap(({ href, dict = [] }) => (href ? [href] : findLinks(dict)))
}

/** Eksport rozbija litery na bajty, więc zamiast „ż" zapisuje „Å¼". */
function joinBytes(text: string): string {
  const bytes = Uint8Array.from(text, (char) => char.charCodeAt(0))
  return new TextDecoder().decode(bytes)
}

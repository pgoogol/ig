import { execFileSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'

const file = (path: string) => join(import.meta.dirname, path)

/** Projekt stoi tu wprost, bo sprzątanie usuwa wolumeny, a zwykły zestaw trzyma w nich notatki. */
function compose(command: string, input?: Buffer) {
  const project = ['--project-name', 'reels-e2e', '--progress', 'quiet']
  const files = ['-f', file('../deploy/compose/docker-compose.yml'), '-f', file('compose.yml')]
  execFileSync('docker', ['compose', ...project, ...files, ...command.split(' ')], {
    input,
    stdio: ['pipe', 'ignore', 'inherit'],
  })
}

/** Stawia osobny zestaw, wgrywa zmyślone rolki i krótki film, a po testach wszystko usuwa. */
export default function setUp() {
  const film = '-f lavfi -i testsrc2=duration=6:size=360x640:rate=15 -c:v libx264 -pix_fmt yuv420p'
  const reels = readFileSync(file('seed.sql'))

  compose('down --volumes') // przerwany przebieg mógł zostawić swoje rolki
  compose('up --detach --build --wait')
  compose('exec -T postgres psql -v ON_ERROR_STOP=1 -U reels -d reels', reels)
  compose(`exec -T reels-service ffmpeg -v error ${film} /data/reels/ZUREK000001.mp4`)
  return () => compose('down --volumes')
}

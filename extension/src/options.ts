import { checkServer, loadServer, saveServer, type Server } from './server'

const form = document.querySelector('form')!
const status = document.querySelector('output')!
const address = document.querySelector<HTMLInputElement>('[name="address"]')!
const token = document.querySelector<HTMLInputElement>('[name="token"]')!

form.addEventListener('submit', async (event) => {
  event.preventDefault()
  const server = { address: new URL(address.value).origin, token: token.value.trim() }
  status.textContent = await connect(server).catch((error: Error) => error.message)
})

const saved = await loadServer()
address.value = saved?.address ?? 'http://localhost:8093'
token.value = saved?.token ?? ''

/** Przeglądarka pyta o zgodę na ten jeden adres. Bez niej rozszerzenie nie dosięgnie serwera. */
async function connect(server: Server): Promise<string> {
  const granted = await chrome.permissions.request({ origins: [`${server.address}/*`] })
  if (!granted) return 'Bez tej zgody rozszerzenie nie połączy się z serwerem'
  await checkServer(server)
  await saveServer(server)
  return 'Połączono. Otwórz rolkę na Instagramie i kliknij ikonę rozszerzenia.'
}

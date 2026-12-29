// Domyślnie zod przyspiesza sprawdzanie kodem tworzonym z tekstu. Polityka CSP tego zabrania, a
// sama próba zostawia błąd w konsoli.

import { z } from 'zod'

z.config({ jitless: true })

export { z }

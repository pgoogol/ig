import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'

import { useLogIn } from '@/features/reels/state/queries'
import { validationMessages } from '@/shared/validationMessages'
import { z } from '@/shared/zod'

const loginSchema = z.object({
  password: z.string().min(1, validationMessages.requiredPassword),
})

type LoginValues = z.infer<typeof loginSchema>

export default function LoginForm() {
  const logIn = useLogIn()
  const { register, handleSubmit, formState } = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
  })
  const error = formState.errors.password?.message ?? logIn.error?.message

  return (
    <main className="login">
      <form
        className="panel form"
        onSubmit={handleSubmit(({ password }) => logIn.mutate(password))}
      >
        <h1>Rolki</h1>
        <label htmlFor="password">Hasło</label>
        <input
          id="password"
          type="password"
          autoComplete="current-password"
          autoFocus
          aria-invalid={Boolean(error)}
          aria-describedby="password-error"
          {...register('password')}
        />
        <p id="password-error" className="field-error" role="alert">
          {error}
        </p>
        <button type="submit" className="primary" disabled={logIn.isPending}>
          {logIn.isPending ? 'Logowanie…' : 'Zaloguj'}
        </button>
      </form>
    </main>
  )
}

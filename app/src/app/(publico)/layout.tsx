export default function PublicoLayout({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-dvh max-w-md flex-col justify-center px-5 py-10">
      <div className="mb-8 flex items-center gap-3">
        <span className="grid h-12 w-12 place-items-center rounded-2xl bg-gradient-to-br from-primary to-primary-deep text-lg font-extrabold text-white shadow-fab">R$</span>
        <span className="text-2xl font-extrabold tracking-tight text-primary-deep">Comissão</span>
      </div>
      {children}
    </main>
  );
}

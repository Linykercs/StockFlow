import { useEffect, useRef } from "react";

// Botão oficial do Google (Google Identity Services). Ele devolve um token assinado pelo Google,
// que o backend confere em POST /auth/google. Sem VITE_GOOGLE_CLIENT_ID o botão não aparece.
const CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID as string | undefined;
const SCRIPT_GOOGLE = "https://accounts.google.com/gsi/client";

interface GoogleIdentity {
  accounts: {
    id: {
      initialize: (opcoes: { client_id: string; callback: (resposta: { credential: string }) => void }) => void;
      renderButton: (elemento: HTMLElement, opcoes: Record<string, string | number>) => void;
    };
  };
}

declare global {
  interface Window { google?: GoogleIdentity }
}

let carregamento: Promise<void> | null = null;

function carregarScript() {
  carregamento ??= new Promise((resolve, reject) => {
    const script = document.createElement("script");
    script.src = SCRIPT_GOOGLE;
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => { carregamento = null; reject(new Error("Não foi possível carregar o login do Google.")); };
    document.head.appendChild(script);
  });
  return carregamento;
}

function BotaoGoogle({ onCredencial, onErro }: { onCredencial: (credencial: string) => void; onErro: (mensagem: string) => void }) {
  const area = useRef<HTMLDivElement>(null);
  // guarda a função mais recente, porque o Google chama o callback registrado no initialize
  const aoReceber = useRef(onCredencial);
  useEffect(() => { aoReceber.current = onCredencial; }, [onCredencial]);

  useEffect(() => {
    if (!CLIENT_ID) return;
    let ativo = true;
    carregarScript()
      .then(() => {
        if (!ativo || !area.current || !window.google) return;
        window.google.accounts.id.initialize({ client_id: CLIENT_ID, callback: (resposta) => aoReceber.current(resposta.credential) });
        window.google.accounts.id.renderButton(area.current, {
          theme: "outline", size: "large", text: "signin_with", shape: "rectangular", locale: "pt-BR",
          width: Math.min(area.current.offsetWidth || 320, 400),
        });
      })
      .catch((erro: Error) => ativo && onErro(erro.message));
    return () => { ativo = false; };
  }, [onErro]);

  if (!CLIENT_ID) return null;
  return <div ref={area} className="flex min-h-[44px] w-full justify-center" />;
}

export default BotaoGoogle;

import type { MetadataRoute } from 'next';
export default function manifest(): MetadataRoute.Manifest {
  return {
    name: 'Comissão', short_name: 'Comissão', description: 'Controle suas comissões por ciclo.',
    start_url: '/dashboard', display: 'standalone', background_color: '#F7F8F7', theme_color: '#0F766E', lang: 'pt-BR',
    icons: [
      { src: '/icon-192.png', sizes: '192x192', type: 'image/png' },
      { src: '/icon-512.png', sizes: '512x512', type: 'image/png' },
      { src: '/icon-maskable.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
    ],
  };
}

const icons = import.meta.glob('../../assets/figma/*.svg', {
  eager: true,
  query: '?url',
  import: 'default',
})

export function Icon({ name, className = '' }) {
  const src = icons['../../assets/figma/' + name + '.svg']
  return <img className={'icon ' + className} src={src} alt="" aria-hidden="true" draggable="false" />
}

export function Icon({ name, className = '' }) {
  const src = new URL(`../../assets/figma/${name}.svg`, import.meta.url).href
  return <img className={'icon ' + className} src={src} alt="" aria-hidden="true" draggable="false" />
}

import { RouteLink } from '../../../app/RouteLink.jsx'
import { Icon } from '../../../shared/ui/Icon.jsx'

export function Breadcrumb({ section, name }) {
  return (
    <nav className="breadcrumb" aria-label="Đường dẫn trang">
      <span>Cơ sở vật chất</span>
      <Icon name="breadcrumb-arrow" />
      {name ? (
        <>
          <RouteLink to={section.path}>{section.label}</RouteLink>
          <Icon name="breadcrumb-arrow" />
          <strong aria-current="page">{name}</strong>
        </>
      ) : <strong aria-current="page">{section.label}</strong>}
    </nav>
  )
}

export function BackToList({ section, button = false }) {
  return (
    <RouteLink className={button ? 'button button-secondary' : 'back-link'} to={section.path}>
      <Icon name="back" /> Quay lại danh sách
    </RouteLink>
  )
}

export function AddButton({ section, onAdd }) {
  return (
    <button className="button button-primary" type="button" onClick={onAdd}>
      <Icon name="add" /> Thêm {section.label.toLowerCase()}
    </button>
  )
}
